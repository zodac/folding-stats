FROM postgres:18.7-alpine

# Security fixes since the image was published
RUN apk upgrade --no-cache

# These scripts should also be copied into the resource folder for PostgresDbManagerTest so they are tested before deployment
COPY ./docker/database/scripts/init/*.sql /docker-entrypoint-initdb.d/

HEALTHCHECK --interval=30s \
            --timeout=5s \
            --start-period=10s \
            --retries=3 \
            CMD [ "pg_isready", "--host", "localhost" ]
