FROM node:25.9.0-alpine AS raml
# Install raml2html
RUN npm install --ignore-scripts -g raml2html@7.8.0

ARG REST_ENDPOINT_URL
ARG TITLE

RUN mkdir /docker/
WORKDIR /docker/

COPY ./docker/frontend/raml/ /docker/frontend/raml/

# Replace environment arguments in RAML files, then build RAML output HTML
SHELL ["/bin/ash", "-o", "pipefail", "-c"]
RUN grep -rl '%REST_ENDPOINT_URL%' . | xargs sed -i "s|%REST_ENDPOINT_URL%|${REST_ENDPOINT_URL}|g" && \
    grep -rl '%TITLE%' . | xargs sed -i "s|%TITLE%|${TITLE}|g" && \
    raml2html --input /docker/frontend/raml/api.raml --output /docker/frontend/api.html

FROM tdewolff/minify:v2.25.1 AS minifier

ARG UPDATE_ENABLED

RUN mkdir /docker/
WORKDIR /docker/

# Copy the JS and CSS files to run the minification
COPY ./docker/frontend/css /docker/frontend/css
COPY ./docker/frontend/js /docker/frontend/js

# Replace environment arguments in JS files
SHELL ["/bin/ash", "-o", "pipefail", "-c"]
RUN grep -rl '%UPDATE_ENABLED%' . | xargs sed -i "s|%UPDATE_ENABLED%|${UPDATE_ENABLED}|g"

# Minify JS and CSS files, then rename to end with *.min.*
WORKDIR /docker/frontend/
RUN minify --recursive --verbose --type=css --output /docker/frontend/site/res/css/ css/ && \
    minify --recursive --verbose --type=js --output /docker/frontend/site/res/js/ js/ && \
    mv /docker/frontend/site/res/js/util/*.js /docker/frontend/site/res/js/ && \
    rm -rf /docker/frontend/site/res/js/util/ && \
    find /docker/frontend/site/res/ -iname "*.css" | sed 's|....$||' | xargs -I {} mv {}.css {}.min.css && \
    find /docker/frontend/site/res/ -iname "*.js" | sed 's|...$||' | xargs -I {} mv {}.js {}.min.js

FROM caddy:2.11.9-alpine AS caddy

# The same version and modules of Caddy, as the official binary is only built again for a new version: until then, it keeps the
# vulnerabilities of the Go release and the libraries that it was built with
FROM golang:1.27.5-alpine AS caddy_builder

WORKDIR /build
COPY --from=caddy /usr/bin/caddy /official/caddy
COPY ./docker/frontend/caddy/main.go ./main.go

SHELL ["/bin/ash", "-o", "pipefail", "-c"]
RUN caddy_version="$(go version -m /official/caddy | awk '$2 == "github.com/caddyserver/caddy/v2" { print $3 }')" && \
    go mod init caddy && \
    go mod edit -require="github.com/caddyserver/caddy/v2@${caddy_version:?}" && \
    go get golang.org/x/net@v0.65.0 github.com/klauspost/compress@v1.21.0 && \
    go mod tidy && \
    CGO_ENABLED=0 go build -trimpath -ldflags "-s -w" -o /caddy .

FROM caddy AS runtime

# Security fixes since the image was published
RUN apk upgrade --no-cache

COPY --from=caddy_builder /caddy /usr/bin/caddy

COPY ./docker/frontend/conf/Caddyfile /etc/caddy/Caddyfile

WORKDIR /srv

# Website structure, where the '.html' extension is optional in the URL
COPY ./docker/frontend/pages/robots.txt \
     ./docker/frontend/pages/*.html \
     ./docker/frontend/pages/historic/*.html \
     ./

# Copy the RAML API and minified JS/CSS files
COPY --from=raml /docker/frontend/api.html ./api.html
COPY --from=minifier /docker/frontend/site/res ./res

# Add a hash to each of the JS files to avoid caching them after changes are made
# Also update all existing HTML pages references to the files to the new name
COPY ./docker/frontend/scripts/hash_files.sh /hash_files.sh
RUN chmod +x /hash_files.sh && \
    sh /hash_files.sh "js" && \
    sh /hash_files.sh "css" && \
    rm -f /hash_files.sh

# Copy the static content (images, 3PP JS/CSS files) only after the src JS files have been renamed and moved
COPY ./docker/frontend/res/img ./res/img
COPY ./docker/frontend/res/js/*.js ./res/js/
COPY ./docker/frontend/res/css/*.css ./res/css/

ARG FORUM_LINK
ARG TITLE

# Replace environment arguments in HTML files
SHELL ["/bin/ash", "-o", "pipefail", "-c"]
RUN grep -rl '%FORUM_LINK%' . | xargs sed -i "s|%FORUM_LINK%|${FORUM_LINK}|g" && \
    grep -rl '%TITLE%' . | xargs sed -i "s|%TITLE%|${TITLE}|g"

HEALTHCHECK --interval=30s \
            --timeout=5s \
            --start-period=10s \
            --retries=3 \
            CMD [ "wget", "--quiet", "--tries=1", "--output-document=/dev/null", "http://127.0.0.1:2019/config/" ]
EXPOSE 443
