# shellcheck shell=bash
# shellcheck disable=SC2154  # REPO_ROOT, HOST_USER and MAVEN_GOALS are set by gate.sh
#
# The lints and tests of the Maven project, instead of the shared java step: the integration and UI tests need the development containers, so
# they are started first, and removed afterwards.
#
# With SONARQUBE_HOST_URL and SONARQUBE_PAT in the environment, the results are also published to SonarQube.

add_step java "Lints and tests of the Maven project" pom.xml
also_runs_for java '*/pom.xml' '*src/*' 'docker/*' .dockerignore docker-compose-dev.yml
# The project's own version, which every release moves: indented once, unlike the versions of anything else
ignores_lines java '^(    |\t)<version>[^<]*</version>[[:space:]]*$'

DEV_STACK=(docker compose --project-name folding-stats-gate --file docker-compose-dev.yml)

stop_dev_stack() { "${DEV_STACK[@]}" down --volumes --remove-orphans; }

step_java() {
    local java maven
    local -a DOCKER_ARGS=() goals=("${MAVEN_GOALS[@]}")
    java="$(grep -oP '<java-release>\K[0-9]+' pom.xml | head -n 1 || true)"
    maven="$(grep -oP '<maven-release>\K[0-9.]+' pom.xml | head -n 1 || true)"

    # Also when the gate is stopped. The tests need an empty database, so nothing is kept from an earlier run either
    trap stop_dev_stack EXIT
    stop_dev_stack
    if ! "${DEV_STACK[@]}" up --build --detach --wait --wait-timeout 300; then
        "${DEV_STACK[@]}" logs --no-color backend-dev database-dev frontend-dev
        return 1
    fi

    mkdir -p "${HOME}/.m2"
    # The host's network, for the published ports of the containers. The embedded PostgreSQL of the unit tests needs a user with a name
    # shellcheck disable=SC2034  # used by run_image
    DOCKER_ARGS=(-u "${HOST_USER}" --network host -v /etc/passwd:/etc/passwd:ro
        -e PMD_JAVA_DISABLE_AUX_CLASSPATH_WARNINGS=true # as in the shared step
        -e MAVEN_CONFIG=/var/maven/.m2 -v "${HOME}/.m2:/var/maven/.m2" -v "${REPO_ROOT}:/app" -w /app)
    if [[ -n "${SONARQUBE_HOST_URL:-}" && -n "${SONARQUBE_PAT:-}" ]]; then
        # By name, so that the token isn't in the arguments of a process
        DOCKER_ARGS+=(-e SONARQUBE_HOST_URL -e SONARQUBE_PAT)
        # The scanner's cache: by default in the user's home, which only root can write to in the container
        DOCKER_ARGS+=(-e SONAR_USER_HOME=/tmp/.sonar)
        goals+=(-Dsonarqube)
    fi
    run_image "maven:${maven}-eclipse-temurin-${java}" mvn --batch-mode --no-transfer-progress -Duser.home=/var/maven "${goals[@]}"
}
