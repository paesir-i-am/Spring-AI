CREATE TABLE IF NOT EXISTS public.face_vector_store (
  id uuid DEFAULT uuid_generate_v4() PRIMARY KEY,
  content text,
  metadata json,
  embedding vector(512)
);