FROM node:25.7.0-alpine AS raml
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

FROM tdewolff/minify:v2.24.10 AS minifier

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

FROM caddy:2.11.9-alpine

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
