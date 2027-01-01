# shellcheck shell=bash

add_step docker:grype "Known vulnerabilities in the production images" 'docker/*' .dockerignore '*pom.xml'
also_runs_for docker:grype 'folding-stats-*/src/main/*'
# Both build the images, so the second one finds every layer in Docker's cache
runs_after docker:grype java

step_docker_grype() {
    local name failed=0
    for name in backend database frontend; do
        docker build --quiet --tag "folding-stats-gate-${name}" --file "docker/${name}/Dockerfile" .
        echo "── ${name}"
        scan_image "folding-stats-gate-${name}" || failed=1
    done
    return "${failed}"
}
