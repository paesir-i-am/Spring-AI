docker run `
--name pgvector `
-d `
-p 5432:5432 `
-e POSTGRES_USER=postgres `
-e POSTGRES_PASSWORD=postgres `
-v pgdata:/var/lib/postgresql/data `
pgvector/pgvector:pg17

<#  맥 버전
      docker run \
       --name pgvector \
       -d \
       -p 5432:5432 \
       -e POSTGRES_USER=postgres \
       -e POSTGRES_PASSWORD=postgres \
       -v pgdata:/var/lib/postgresql/data \
       pgvector/pgvector:pg17
        #>