from fastapi import FastAPI, UploadFile, File, HTTPException
from fastapi.responses import StreamingResponse, JSONResponse
from ultralytics import YOLO
import uvicorn
import cv2
import numpy as np
import io
import onnxruntime as ort

# FastAPI 애플리케이션 인스턴스 생성
app = FastAPI()

# -----------------------------------------------------------------------------
# 1) YOLO Face 모델 로드
#    - 얼굴 검출을 위해 Ultralytics YOLO 모델을 사용
#    - 모델 파일 다운로드: https://github.com/akanametov/yolo-face?tab=readme-ov-file
#    - yolov8n-face.pt: 작은 경량 모델
# -----------------------------------------------------------------------------
model = YOLO("yolov8n-face.pt")

# -----------------------------------------------------------------------------
# 2) ONNX 임베딩 세션 로드 (ArcFace 예시)
#    - 얼굴 특징 벡터를 생성하기 위해 ArcFace ONNX 모델 사용
#    - 모델 파일 다운로드: https://github.com/deepinsight/insightface/tree/master/model_zoo
#    - onnxruntime.InferenceSession: ONNX 모델을 실행하는 세션 생성
#    - onnx_input_name: ONNX 모델 입력 텐서 이름 조회
# -----------------------------------------------------------------------------
onnx_session = ort.InferenceSession("arcface_r50.onnx")
onnx_input_name = onnx_session.get_inputs()[0].name


def crop_face_bytes(image_bytes: bytes) -> bytes:
    """
    바이트 배열로 전달된 원본 이미지에서 첫 번째 얼굴만 검출·크롭하여
    JPEG 인코딩 바이트로 반환하는 함수

    Args:
        image_bytes (bytes): 원본 이미지의 바이너리 데이터

    Returns:
        bytes: 얼굴 영역을 JPEG로 인코딩한 바이너리 데이터

    Raises:
        ValueError: 이미지 디코딩, 얼굴 미검출, 인코딩 실패 시 예외 발생
    """
    # 1) 바이트 배열을 OpenCV 이미지로 디코딩
    nparr = np.frombuffer(image_bytes, np.uint8)
    img = cv2.imdecode(nparr, cv2.IMREAD_COLOR)
    if img is None:
        raise ValueError("이미지 디코딩 실패")

    # 2) YOLO 모델로 얼굴 검출 (results.boxes: 검출된 바운딩 박스 리스트)
    results = model(img)[0]
    if len(results.boxes) == 0:
        raise ValueError("얼굴을 찾지 못했습니다")

    # 3) 첫 번째 검출된 얼굴 영역 좌표 추출 (x1, y1, x2, y2)
    x1, y1, x2, y2 = map(int, results.boxes.xyxy[0].tolist())

    # 4) 원본 이미지에서 얼굴 영역 크롭
    face = img[y1:y2, x1:x2]

    # 5) 크롭된 얼굴 이미지를 JPEG로 인코딩
    success, encoded = cv2.imencode(".jpg", face)
    if not success:
        raise ValueError("얼굴 인코딩 실패")

    # 6) JPEG 바이트 반환
    return encoded.tobytes()


def embedded_face_arcface(face_bytes: bytes) -> list[float]:
    """
    얼굴 크롭된 JPEG 바이트를 받아 ArcFace ONNX 모델로 임베딩 벡터를 반환하는 함수

    Args:
        face_bytes (bytes): 크롭 후 JPEG로 인코딩된 얼굴 이미지 바이트 데이터

    Returns:
        list[float]: 길이가 512인 임베딩 벡터

    Raises:
        ValueError: 디코딩, ONNX 실행, 벡터 정규화 실패 시 예외 발생
    """
    # 1) JPEG 바이트를 OpenCV 이미지로 디코딩
    nparr = np.frombuffer(face_bytes, np.uint8)
    img = cv2.imdecode(nparr, cv2.IMREAD_COLOR)
    if img is None:
        raise ValueError("얼굴 이미지 디코딩 실패")

    # 2) BGR -> RGB 변환 (ArcFace 모델은 RGB 입력 기대)
    rgb = cv2.cvtColor(img, cv2.COLOR_BGR2RGB)

    # 3) 전처리: 크기 조정, 스케일링, 정규화
    #    - 모델 입력 크기: 112x112
    #    - [0, 1]로 스케일, 평균 0.5, 표준편차 0.5로 정규화
    face = cv2.resize(rgb, (112, 112)).astype(np.float32) / 255.0
    face = (face - 0.5) / 0.5
    #    - 차원 변경: (H, W, C) -> (1, C, H, W)
    inp = np.transpose(face, (2, 0, 1))[None, ...]

    # 4) ONNX Runtime 세션 실행
    try:
        outputs = onnx_session.run(None, {onnx_input_name: inp})
    except Exception as ex:
        raise ValueError(f"ONNX 런타임 오류: {ex}") from ex

    # 5) 결과 벡터 추출 및 정규화 (l2 노름)
    raw = outputs[0].flatten()
    norm = np.linalg.norm(raw)
    if norm == 0:
        raise ValueError("임베딩 벡터의 크기가 0입니다.")
    normalized = raw / norm

    # 6) Python 리스트로 변환하여 반환
    return normalized.tolist()


@app.post("/get-face-image")
async def get_face_image(file: UploadFile = File(...)):
    """
    원본 이미지를 받아 얼굴만 크롭한 JPEG 바이너리를 반환하는 엔드포인트

    - HTTP Method: POST
    - Path: /get-face-image/
    - Request: form-data로 이미지 파일 업로드
    - Response: image/jpeg 스트리밍
    """
    # 업로드된 파일의 바이트 읽기
    data = await file.read()

    try:
        # 얼굴 크롭 및 JPEG 바이트 생성
        face_jpeg = crop_face_bytes(data)
    except ValueError as e:
        msg = str(e)
        # 오류 종류에 따라 HTTP 상태 코드 매핑
        if "디코딩" in msg:
            raise HTTPException(status_code=400, detail=msg)
        elif "찾지 못했" in msg:
            raise HTTPException(status_code=404, detail=msg)
        else:
            raise HTTPException(status_code=500, detail=msg)

    # StreamingResponse로 JPEG 바이트 스트리밍
    return StreamingResponse(io.BytesIO(face_jpeg), media_type="image/jpeg")


@app.post("/get-face-vector")
async def get_face_vector(file: UploadFile = File(...)):
    """
    원본 이미지를 받아
    1) 얼굴만 크롭 (crop_face_bytes)
    2) 얼굴 임베딩 벡터 생성 (embedded_face_arcface)
    3) JSON 형식으로 벡터 반환

    - HTTP Method: POST
    - Path: /get-face-vector/
    - Request: form-data로 이미지 파일 업로드
    - Response: application/json
    """
    # 업로드된 파일의 바이트 읽기
    data = await file.read()

    try:
        # 1) 얼굴 크롭된 JPEG 바이트 획득
        face_bytes = crop_face_bytes(data)
        # 2) ArcFace 모델로 임베딩 벡터 생성
        vector = embedded_face_arcface(face_bytes)
    except ValueError as e:
        msg = str(e)
        # 오류 종류에 따라 HTTP 상태 코드 매핑
        if "디코딩" in msg:
            raise HTTPException(status_code=400, detail=msg)
        elif "찾지 못했" in msg:
            raise HTTPException(status_code=404, detail=msg)
        else:
            raise HTTPException(status_code=500, detail=msg)

    # JSONResponse로 벡터 반환
    return JSONResponse(content={"vector": vector})


if __name__ == "__main__":
    # uvicorn을 사용하여 개발 서버 실행
    # 모든 네트워크 인터페이스에서 들어오는 요청을 수신
    uvicorn.run(app, host="0.0.0.0", port=8000)
