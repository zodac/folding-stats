/*
 * BSD Zero Clause License
 *
 * Copyright (c) 2021-2027 zodac.net
 *
 * Permission to use, copy, modify, and/or distribute this software for any
 * purpose with or without fee is hereby granted.
 *
 * THE SOFTWARE IS PROVIDED "AS IS" AND THE AUTHOR DISCLAIMS ALL WARRANTIES
 * WITH REGARD TO THIS SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF
 * MERCHANTABILITY AND FITNESS. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY
 * SPECIAL, DIRECT, INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY DAMAGES
 * WHATSOEVER RESULTING FROM LOSS OF USE, DATA OR PROFITS, WHETHER IN AN
 * ACTION OF CONTRACT, NEGLIGENCE OR OTHER TORTIOUS ACTION, ARISING OUT OF OR
 * IN CONNECTION WITH THE USE OR PERFORMANCE OF THIS SOFTWARE.
 */
function createHardware() {
    const hardwareName = document.getElementById('hardware_create_name').value.trim()
    const displayName = document.getElementById('hardware_create_display_name').value.trim()
    const hardwareMake = document.getElementById('hardware_create_hardware_make_input').value.trim()
    const hardwareType = document.getElementById('hardware_create_hardware_type_input').value.trim()
    const multiplier = document.getElementById('hardware_create_multiplier').value.trim()
    const averagePpd = document.getElementById('hardware_create_average_ppd').value.trim().replaceAll(',', '')

    const requestData = JSON.stringify(
        {
            'hardwareName': html_escape(hardwareName),
            'displayName': html_escape(displayName),
            'hardwareMake': getHardwareMakeBackend(html_escape(hardwareMake)),
            'hardwareType': getHardwareTypeBackend(html_escape(hardwareType)),
            'multiplier': html_escape(multiplier),
            'averagePpd': html_escape(averagePpd),
        }
    )

    show('loader')
    fetch(`${REST_ENDPOINT_URL}/hardware`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': sessionGet('Authorization')
        },
        body: requestData
    })
        .then(response => {
            hide('loader')

            if (response.status !== HTTP_CREATED) {
                failureToast(`Hardware create failed with code: ${response.status}`)
                response.json()
                    .then(errorResponse => {
                        logError(JSON.stringify(errorResponse, null, 2))
                    })
                return
            }

            document.getElementById('hardware_create_name').value = ''
            document.getElementById('hardware_create_display_name').value = ''
            document.getElementById('hardware_create_hardware_make_input').value = ''
            document.getElementById('hardware_create_hardware_type_input').value = ''
            document.getElementById('hardware_create_multiplier').value = ''
            document.getElementById('hardware_create_average_ppd').value = ''
            successToast(`Hardware '${displayName}' created`)
            loadHardware()
        })
        .catch((error) => {
            hide('loader')
            logError('Unexpected error creating hardware: ', error)
            return false
        })
}

function updateHardware() {
    const hardwareId = document.getElementById('hardware_update_id').value.trim()
    const hardwareName = document.getElementById('hardware_update_name').value.trim()
    const displayName = document.getElementById('hardware_update_display_name').value.trim()
    const hardwareMake = document.getElementById('hardware_update_hardware_make_input').value.trim()
    const hardwareType = document.getElementById('hardware_update_hardware_type_input').value.trim()
    const multiplier = document.getElementById('hardware_update_multiplier').value.trim()
    const averagePpd = document.getElementById('hardware_update_average_ppd').value.trim().replaceAll(',', '')

    const requestData = JSON.stringify(
        {
            'hardwareName': html_escape(hardwareName),
            'displayName': html_escape(displayName),
            'hardwareMake': getHardwareMakeBackend(html_escape(hardwareMake)),
            'hardwareType': getHardwareTypeBackend(html_escape(hardwareType)),
            'multiplier': html_escape(multiplier),
            'averagePpd': html_escape(averagePpd),
        }
    )

    show('loader')
    fetch(`${REST_ENDPOINT_URL}/hardware/${hardwareId}`, {
        method: 'PUT',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': sessionGet('Authorization')
        },
        body: requestData
    })
        .then(response => {
            hide('loader')

            if (response.status !== HTTP_OK) {
                failureToast(`Hardware update failed with code: ${response.status}`)
                response.json()
                    .then(errorResponse => {
                        logError(JSON.stringify(errorResponse, null, 2))
                    })
                return
            }

            document.getElementById('hardware_update_selector_input').value = ''
            document.getElementById('hardware_update_id').value = ''
            document.getElementById('hardware_update_name').value = ''
            document.getElementById('hardware_update_display_name').value = ''
            document.getElementById('hardware_update_hardware_make_input').value = ''
            document.getElementById('hardware_update_hardware_type_input').value = ''
            document.getElementById('hardware_update_multiplier').value = ''
            document.getElementById('hardware_update_average_ppd').value = ''

            hardwareFields = document.querySelectorAll('.hardware_update')
            for (const hardwareField of hardwareFields) {
                hideElement(hardwareField)
            }

            successToast(`Hardware '${displayName}' updated`)
            loadHardware()
        })
        .catch((error) => {
            hide('loader')
            logError('Unexpected error updating hardware: ', error)
            return false
        })
}

function deleteHardware() {
    const hardwareId = document.getElementById('hardware_delete_id').value.trim()
    const displayName = document.getElementById('hardware_delete_display_name').value.trim()

    show('loader')
    fetch(`${REST_ENDPOINT_URL}/hardware/${hardwareId}`, {
        method: 'DELETE',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': sessionGet('Authorization')
        }
    })
        .then(response => {
            hide('loader')

            if (response.status !== HTTP_OK) {
                failureToast(`Hardware delete failed with code: ${response.status}`)
                response.json()
                    .then(errorResponse => {
                        logError(JSON.stringify(errorResponse, null, 2))
                    })
                return
            }

            document.getElementById('hardware_delete_selector_input').value = ''
            document.getElementById('hardware_delete_id').value = ''
            document.getElementById('hardware_delete_name').value = ''
            document.getElementById('hardware_delete_display_name').value = ''
            document.getElementById('hardware_delete_hardware_make_input').value = ''
            document.getElementById('hardware_delete_hardware_type_input').value = ''
            document.getElementById('hardware_delete_multiplier').value = ''
            document.getElementById('hardware_delete_average_ppd').value = ''

            hardwareFields = document.querySelectorAll('.hardware_delete')
            for (const hardwareField of hardwareFields) {
                hideElement(hardwareField)
            }

            successToast(`Hardware '${displayName}' deleted`)
            loadHardware()
        })
        .catch((error) => {
            hide('loader')
            logError('Unexpected error deleting hardware: ', error)
            return false
        })
}

function createTeam() {
    const teamName = document.getElementById('team_create_name').value.trim()
    const teamDescription = document.getElementById('team_create_description').value.trim()
    const forumLink = document.getElementById('team_create_forum_link').value.trim()

    const requestData = JSON.stringify(
        {
            'teamName': html_escape(teamName),
            'teamDescription': html_escape(teamDescription),
            'forumLink': html_escape(forumLink)
        }
    )

    show('loader')
    fetch(`${REST_ENDPOINT_URL}/teams`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': sessionGet('Authorization')
        },
        body: requestData
    })
        .then(response => {
            hide('loader')

            if (response.status !== HTTP_CREATED) {
                failureToast(`Team create failed with code: ${response.status}`)
                response.json()
                    .then(errorResponse => {
                        logError(JSON.stringify(errorResponse, null, 2))
                    })
                return
            }

            document.getElementById('team_create_name').value = ''
            document.getElementById('team_create_description').value = ''
            document.getElementById('team_create_forum_link').value = ''
            successToast(`Team '${teamName}' created`)
            loadTeams()
        })
        .catch((error) => {
            hide('loader')
            logError('Unexpected error creating team: ', error)
            return false
        })
}

function updateTeam() {
    const teamId = document.getElementById('team_update_id').value.trim()
    const teamName = document.getElementById('team_update_name').value.trim()
    const teamDescription = document.getElementById('team_update_description').value.trim()
    const forumLink = document.getElementById('team_update_forum_link').value.trim()

    const requestData = JSON.stringify(
        {
            'teamName': html_escape(teamName),
            'teamDescription': html_escape(teamDescription),
            'forumLink': html_escape(forumLink)
        }
    )

    show('loader')
    fetch(`${REST_ENDPOINT_URL}/teams/${teamId}`, {
        method: 'PUT',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': sessionGet('Authorization')
        },
        body: requestData
    })
        .then(response => {
            hide('loader')

            if (response.status !== HTTP_OK) {
                failureToast(`Team update failed with code: ${response.status}`)
                response.json()
                    .then(errorResponse => {
                        logError(JSON.stringify(errorResponse, null, 2))
                    })
                return
            }

            document.getElementById('team_update_selector_input').value = ''
            document.getElementById('team_update_id').value = ''
            document.getElementById('team_update_name').value = ''
            document.getElementById('team_update_description').value = ''
            document.getElementById('team_update_forum_link').value = ''

            teamFields = document.querySelectorAll('.team_update')
            for (const teamField of teamFields) {
                hideElement(teamField)
            }

            successToast(`Team '${teamName}' updated`)
            loadTeams()
        })
        .catch((error) => {
            hide('loader')
            logError('Unexpected error updating team: ', error)
            return false
        })
}

function deleteTeam() {
    const teamId = document.getElementById('team_delete_id').value.trim()
    const teamName = document.getElementById('team_delete_name').value.trim()

    show('loader')
    fetch(`${REST_ENDPOINT_URL}/teams/${teamId}`, {
        method: 'DELETE',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': sessionGet('Authorization')
        }
    })
        .then(response => {
            hide('loader')

            if (response.status !== HTTP_OK) {
                failureToast(`Team delete failed with code: ${response.status}`)
                response.json()
                    .then(errorResponse => {
                        logError(JSON.stringify(errorResponse, null, 2))
                    })
                return
            }

            document.getElementById('team_delete_selector_input').value = ''
            document.getElementById('team_delete_id').value = ''
            document.getElementById('team_delete_name').value = ''
            document.getElementById('team_delete_description').value = ''
            document.getElementById('team_delete_forum_link').value = ''

            teamFields = document.querySelectorAll('.team_delete')
            for (const teamField of teamFields) {
                hideElement(teamField)
            }

            successToast(`Team '${teamName}' deleted`)
            loadTeams()
        })
        .catch((error) => {
            hide('loader')
            logError('Unexpected error deleting team: ', error)
            return false
        })
}

function createUser() {
    const foldingUserName = document.getElementById('user_create_folding_name').value.trim()
    const displayName = document.getElementById('user_create_display_name').value.trim()
    const passkey = document.getElementById('user_create_passkey').value.trim()
    const category = document.getElementById('user_create_category_input').value.trim()
    const profileLink = document.getElementById('user_create_profile_link').value.trim()
    const liveStatsLink = document.getElementById('user_create_live_stats_link').value.trim()
    const hardwareName = document.getElementById('user_create_hardware_selector_input').value.trim()
    const teamName = document.getElementById('user_create_team_selector_input').value.trim()
    const isCaptain = document.getElementById('user_create_is_captain').checked

    const hardwareUrl = `${REST_ENDPOINT_URL}/hardware/fields?hardwareName=${encodeURIComponent(hardwareName)}`
    fetch(hardwareUrl)
        .then(response => {
            return response.json()
        })
        .then(function (jsonResponse) {
            const hardwareId = jsonResponse.id

            const teamUrl = `${REST_ENDPOINT_URL}/teams/fields?teamName=${encodeURIComponent(teamName)}`
            fetch(teamUrl)
                .then(response => {
                    return response.json()
                })
                .then(function (teamJson) {
                    const teamId = teamJson.id

                    const requestData = JSON.stringify(
                        {
                            'foldingUserName': html_escape(foldingUserName),
                            'displayName': html_escape(displayName),
                            'passkey': html_escape(passkey),
                            'category': getCategoryBackend(html_escape(category)),
                            'profileLink': html_escape(profileLink),
                            'liveStatsLink': html_escape(liveStatsLink),
                            'hardwareId': html_escape(hardwareId),
                            'teamId': html_escape(teamId),
                            'userIsCaptain': html_escape(isCaptain)
                        }
                    )

                    show('loader')
                    const url = encodeURI(`${REST_ENDPOINT_URL}/users`)
                    fetch(url, {
                        method: 'POST',
                        headers: {
                            'Content-Type': 'application/json',
                            'Authorization': sessionGet('Authorization')
                        },
                        body: requestData
                    })
                        .then(response => {
                            hide('loader')

                            if (response.status !== HTTP_CREATED) {
                                failureToast(`User create failed with code: ${response.status}`)
                                response.json()
                                    .then(errorResponse => {
                                        logError(JSON.stringify(errorResponse, null, 2))
                                    })
                                return
                            }

                            document.getElementById('user_create_folding_name').value = ''
                            document.getElementById('user_create_display_name').value = ''
                            document.getElementById('user_create_passkey').value = ''
                            document.getElementById('user_create_category_input').value = ''
                            document.getElementById('user_create_profile_link').value = ''
                            document.getElementById('user_create_live_stats_link').value = ''
                            document.getElementById('user_create_hardware_selector_input').value = ''
                            document.getElementById('user_create_team_selector_input').value = ''
                            document.getElementById('user_create_is_captain').checked = false

                            successToast(`User '${displayName}' created`)
                            loadUsersAdmin()
                        })
                        .catch((error) => {
                            hide('loader')
                            logError('Unexpected error creating user: ', error)
                            return false
                        })
                })
        })
}

function updateUser() {
    const userId = document.getElementById('user_update_id').value
    const foldingUserName = document.getElementById('user_update_folding_name').value.trim()
    const displayName = document.getElementById('user_update_display_name').value.trim()
    const passkey = document.getElementById('user_update_passkey').value.trim()
    const category = document.getElementById('user_update_category_input').value.trim()
    const profileLink = document.getElementById('user_update_profile_link').value.trim()
    const liveStatsLink = document.getElementById('user_update_live_stats_link').value.trim()
    const hardwareName = document.getElementById('user_update_hardware_selector_input').value.trim()
    const teamName = document.getElementById('user_update_team_selector_input').value.trim()
    const isCaptain = document.getElementById('user_update_is_captain').checked

    const hardwareUrl = `${REST_ENDPOINT_URL}/hardware/fields?hardwareName=${encodeURIComponent(hardwareName)}`
    fetch(hardwareUrl)
        .then(response => {
            return response.json()
        })
        .then(function (jsonResponse) {
            const hardwareId = jsonResponse.id

            const teamUrl = `${REST_ENDPOINT_URL}/teams/fields?teamName=${encodeURIComponent(teamName)}`
            fetch(teamUrl)
                .then(response => {
                    return response.json()
                })
                .then(function (teamJson) {
                    const teamId = teamJson.id

                    const requestData = JSON.stringify(
                        {
                            'foldingUserName': html_escape(foldingUserName),
                            'displayName': html_escape(displayName),
                            'passkey': html_escape(passkey),
                            'category': getCategoryBackend(html_escape(category)),
                            'profileLink': html_escape(profileLink),
                            'liveStatsLink': html_escape(liveStatsLink),
                            'hardwareId': html_escape(hardwareId),
                            'teamId': html_escape(teamId),
                            'userIsCaptain': html_escape(isCaptain)
                        }
                    )

                    show('loader')
                    const url = encodeURI(`${REST_ENDPOINT_URL}/users/${userId}`)
                    fetch(url, {
                        method: 'PUT',
                        headers: {
                            'Content-Type': 'application/json',
                            'Authorization': sessionGet('Authorization')
                        },
                        body: requestData
                    })
                        .then(response => {
                            hide('loader')

                            if (response.status !== HTTP_OK) {
                                failureToast(`User update failed with code: ${response.status}`)
                                response.json()
                                    .then(errorResponse => {
                                        logError(JSON.stringify(errorResponse, null, 2))
                                    })
                                return
                            }

                            document.getElementById('user_update_selector_input').value = ''
                            document.getElementById('user_update_id').value = ''
                            document.getElementById('user_update_folding_name').value = ''
                            document.getElementById('user_update_display_name').value = ''
                            document.getElementById('user_update_passkey').value = ''
                            document.getElementById('user_update_category_input').value = ''
                            document.getElementById('user_update_profile_link').value = ''
                            document.getElementById('user_update_live_stats_link').value = ''
                            document.getElementById('user_update_hardware_selector_input').value = ''
                            document.getElementById('user_update_team_selector_input').value = ''
                            document.getElementById('user_update_is_captain').checked = false

                            userFields = document.querySelectorAll('.user_update')
                            for (const userField of userFields) {
                                hideElement(userField)
                            }

                            successToast(`User '${displayName}' updated`)
                            loadUsersAdmin()
                        })
                        .catch((error) => {
                            hide('loader')
                            logError('Unexpected error updating user: ', error)
                            return false
                        })
                })
        })
}

function deleteUser() {
    const userId = document.getElementById('user_delete_id').value
    const displayName = document.getElementById('user_delete_display_name').value

    show('loader')
    const url = encodeURI(`${REST_ENDPOINT_URL}/users/${userId}`)
    fetch(url, {
        method: 'DELETE',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': sessionGet('Authorization')
        }
    })
        .then(response => {
            hide('loader')

            if (response.status !== HTTP_OK) {
                failureToast(`User delete failed with code: ${response.status}`)
                response.json()
                    .then(errorResponse => {
                        logError(JSON.stringify(errorResponse, null, 2))
                    })
                return
            }

            document.getElementById('user_delete_selector_input').value = ''
            document.getElementById('user_delete_id').value = ''
            document.getElementById('user_delete_folding_name').value = ''
            document.getElementById('user_delete_display_name').value = ''
            document.getElementById('user_delete_passkey').value = ''
            document.getElementById('user_delete_category_input').value = ''
            document.getElementById('user_delete_profile_link').value = ''
            document.getElementById('user_delete_live_stats_link').value = ''
            document.getElementById('user_delete_hardware_selector_input').value = ''
            document.getElementById('user_delete_team_selector_input').value = ''
            document.getElementById('user_delete_is_captain').checked = false

            userFields = document.querySelectorAll('.user_delete')
            for (const userField of userFields) {
                hideElement(userField)
            }

            successToast(`User '${displayName}' deleted`)
            loadUsersAdmin()
        })
        .catch((error) => {
            hide('loader')
            logError('Unexpected error deleting user: ', error)
            return false
        })
}

function offsetUser() {
    const userId = document.getElementById('user_offset_id').value
    const displayName = document.getElementById('user_offset_display_name').value

    show('loader')
    const url = encodeURI(`${REST_ENDPOINT_URL}/stats/users/${userId}`)
    fetch(url)
        .then(response => {
            return response.json()
        })
        .then(function (jsonResponse) {
            const startPoints = jsonResponse.multipliedPoints
            const startUnits = jsonResponse.units
            const endPoints = document.getElementById('user_offset_points').value.replaceAll(',', '')
            const endUnits = document.getElementById('user_offset_units').value.replaceAll(',', '')

            const offsetPoints = (endPoints - startPoints)
            const offsetUnits = (endUnits - startUnits)

            const requestData = JSON.stringify(
                {
                    'multipliedPointsOffset': html_escape(offsetPoints),
                    'unitsOffset': html_escape(offsetUnits)
                }
            )

            const statsUrl = encodeURI(`${REST_ENDPOINT_URL}/stats/users/${userId}`)
            fetch(statsUrl, {
                method: 'PATCH',
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': sessionGet('Authorization')
                },
                body: requestData
            })
                .then(response => {
                    hide('loader')

                    if (response.status !== HTTP_OK) {
                        failureToast(`User stats offset failed with code: ${response.status}`)
                        response.json()
                            .then(errorResponse => {
                                logError(JSON.stringify(errorResponse, null, 2))
                            })
                        return
                    }

                    document.getElementById('user_offset_selector_input').value = ''
                    document.getElementById('user_offset_id').value = ''
                    document.getElementById('user_offset_folding_name').value = ''
                    document.getElementById('user_offset_display_name').value = ''
                    document.getElementById('user_offset_category_input').value = ''
                    document.getElementById('user_offset_hardware_selector_input').value = ''
                    document.getElementById('user_offset_team_selector_input').value = ''
                    document.getElementById('user_offset_points').value = ''
                    document.getElementById('user_offset_units').value = ''

                    userFields = document.querySelectorAll('.user_offset')
                    for (const userField of userFields) {
                        hideElement(userField)
                    }

                    successToast(`User '${displayName}' stats updated: ${offsetPoints} points, ${offsetUnits} units`)
                    loadUsersAdmin()
                })
                .catch((error) => {
                    hide('loader')
                    logError('Unexpected error offsetting user stats: ', error)
                    return false
                })
        })
}

function createUserChange() {
    const userId = document.getElementById('user_change_create_id').value
    const existingPasskey = document.getElementById('user_change_create_existing_passkey').value.trim()
    const foldingUserName = document.getElementById('user_change_create_folding_name').value.trim()
    const passkey = document.getElementById('user_change_create_passkey').value.trim()
    const liveStatsLink = document.getElementById('user_change_create_live_stats_link').value.trim()
    const hardwareName = document.getElementById('user_change_create_hardware_selector_input').value.trim()
    const when = document.getElementById('user_change_create_when_input').value.trim()

    const hardwareUrl = `${REST_ENDPOINT_URL}/hardware/fields?hardwareName=${encodeURIComponent(hardwareName)}`
    fetch(hardwareUrl)
        .then(response => {
            return response.json()
        })
        .then(function (jsonResponse) {
            const hardwareId = jsonResponse.id
            const isImmediateChange = when === 'Immediately'

            const requestData = JSON.stringify(
                {
                    'userId': html_escape(userId),
                    'existingPasskey': html_escape(existingPasskey),
                    'foldingUserName': html_escape(foldingUserName),
                    'passkey': html_escape(passkey),
                    'liveStatsLink': html_escape(liveStatsLink),
                    'hardwareId': html_escape(hardwareId),
                    'immediate': isImmediateChange
                }
            )

            show('loader')
            const url = encodeURI(`${REST_ENDPOINT_URL}/changes`)
            fetch(url, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json'
                },
                body: requestData
            })
                .then(response => {
                    hide('loader')

                    if (response.status === HTTP_CONFLICT) {
                        response.json()
                            .then(errorResponse => {
                                failureToastPermanent('Request already exists!')
                                logError(JSON.stringify(errorResponse, null, 2))
                            })
                        return
                    } else if (response.status !== HTTP_CREATED) {
                        response.json()
                            .then(errorResponse => {
                                failureToastPermanent(`Failure: ${errorResponse.errors}`)
                                logError(JSON.stringify(errorResponse, null, 2))
                            })
                        return
                    }

                    document.getElementById('user_change_user_selector_input').value = ''
                    document.getElementById('user_change_create_id').value = ''
                    document.getElementById('user_change_create_existing_passkey').value = ''
                    document.getElementById('user_change_create_folding_name').value = ''
                    document.getElementById('user_change_create_passkey').value = ''
                    document.getElementById('user_change_create_live_stats_link').value = ''
                    document.getElementById('user_change_create_hardware_selector_input').value = ''
                    document.getElementById('user_change_create_when_input').value = ''

                    userCreateFields = document.querySelectorAll('.user_change_create')
                    for (const userCreateField of userCreateFields) {
                        hideElement(userCreateField)
                    }

                    successToast('Request created')
                    loadPendingUserChanges()
                })
                .catch((error) => {
                    hide('loader')
                    logError('Unexpected error creating request: ', error)
                    return false
                })
        })
}

function approveUserChangeNow(id) {
    const url = encodeURI(`${REST_ENDPOINT_URL}/changes/${id}/approve/immediate`)
    fetch(url, {
        method: 'PUT',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': sessionGet('Authorization')
        }
    })
        .then(() => {
            hide('loader')
            successToast('Request approved (now)')

            loadPendingUserChangesAdmin()
            loadCompletedUserChangesAdmin()
            loadUsersAdmin()
        })
        .catch((error) => {
            hide('loader')
            logError('Unexpected error approving request (now): ', error)
            return false
        })
}

function approveUserChangeNextMonth(id) {
    const url = encodeURI(`${REST_ENDPOINT_URL}/changes/${id}/approve/next`)
    fetch(url, {
        method: 'PUT',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': sessionGet('Authorization')
        }
    })
        .then(() => {
            hide('loader')
            successToast('Request approved (next month)')

            loadPendingUserChangesAdmin()
            loadCompletedUserChangesAdmin()
        })
        .catch((error) => {
            hide('loader')
            logError('Unexpected error approving request (next month): ', error)
            return false
        })
}

function rejectUserChange(id) {
    const url = encodeURI(`${REST_ENDPOINT_URL}/changes/${id}/reject`)
    fetch(url, {
        method: 'PUT',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': sessionGet('Authorization')
        }
    })
        .then(() => {
            hide('loader')
            successToast('Request rejected')

            loadPendingUserChangesAdmin()
            loadCompletedUserChangesAdmin()
        })
        .catch((error) => {
            hide('loader')
            logError('Unexpected error rejecting request: ', error)
            return false
        })
}
