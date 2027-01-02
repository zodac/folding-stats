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

package net.zodac.folding.test.ui.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Objects;
import net.zodac.folding.api.tc.Category;
import net.zodac.folding.api.tc.Hardware;
import net.zodac.folding.api.tc.HardwareMake;
import net.zodac.folding.api.tc.HardwareType;
import net.zodac.folding.api.tc.Team;
import net.zodac.folding.api.tc.User;
import net.zodac.folding.client.java.request.HardwareRequestSender;
import net.zodac.folding.client.java.request.TeamRequestSender;
import net.zodac.folding.client.java.request.UserChangeRequestSender;
import net.zodac.folding.client.java.request.UserRequestSender;
import net.zodac.folding.client.java.response.HardwareResponseParser;
import net.zodac.folding.client.java.response.TeamResponseParser;
import net.zodac.folding.client.java.response.UserResponseParser;
import net.zodac.folding.rest.api.exception.FoldingRestException;
import net.zodac.folding.rest.api.header.ContentType;
import net.zodac.folding.rest.api.header.RestHeader;
import net.zodac.folding.rest.api.tc.request.HardwareRequest;
import net.zodac.folding.rest.api.tc.request.TeamRequest;
import net.zodac.folding.rest.api.tc.request.UserChangeRequest;
import net.zodac.folding.rest.api.tc.request.UserRequest;
import net.zodac.folding.rest.api.util.RestUtilConstants;

/**
 * A {@link User} in a {@link Team}, for the tests of pages which need some data to show.
 *
 * <p>
 * They are created through the REST API, so that they are also in the caches of the system. The stats can only be added to the database.
 *
 * @param hardware the {@link Hardware} of the {@link User}
 * @param team     the {@link Team} of the {@link User}
 * @param user     the {@link User}
 */
public record TestCompetitor(Hardware hardware, Team team, User user) {

    /**
     * The username of an admin of the development environment.
     */
    public static final String ADMIN_USERNAME = "root";

    /**
     * The password of an admin of the development environment.
     */
    public static final String ADMIN_PASSWORD = "shroot";

    private static final String TEST_IP_ADDRESS = System.getProperty("testIpAddress", "127.0.0.1"); // NOPMD: AvoidUsingHardCodedIP - Fine here
    private static final String FOLDING_URL = String.format("http://%s:8080/folding", TEST_IP_ADDRESS);
    private static final String JDBC_URL = String.format("jdbc:postgresql://%s:5433/folding_db", TEST_IP_ADDRESS);
    private static final String PASSKEY = "DummyPasskey12345678901234567890";

    private static final HardwareRequestSender HARDWARE_REQUEST_SENDER = HardwareRequestSender.createWithUrl(FOLDING_URL);
    private static final TeamRequestSender TEAM_REQUEST_SENDER = TeamRequestSender.createWithUrl(FOLDING_URL);
    private static final UserRequestSender USER_REQUEST_SENDER = UserRequestSender.createWithUrl(FOLDING_URL);
    private static final UserChangeRequestSender USER_CHANGE_REQUEST_SENDER = UserChangeRequestSender.createWithUrl(FOLDING_URL);

    /**
     * Creates a {@link User}, with its own {@link Team} and {@link Hardware}.
     *
     * @param name the start of all of their names
     * @return the created {@link TestCompetitor}
     * @throws FoldingRestException thrown if an error occurs connecting to the REST API
     */
    public static TestCompetitor create(final String name) throws FoldingRestException {
        final String hardwareName = name + "Hardware";
        final HardwareRequest hardwareRequest =
            new HardwareRequest(hardwareName, hardwareName, HardwareMake.NVIDIA.toString(), HardwareType.GPU.toString(), 1.00d, 1L);
        final Hardware hardware = HardwareResponseParser.create(
            created(HARDWARE_REQUEST_SENDER.create(hardwareRequest, ADMIN_USERNAME, ADMIN_PASSWORD)));

        final TeamRequest teamRequest = new TeamRequest(name + "Team", null, null);
        final Team team = TeamResponseParser.create(created(TEAM_REQUEST_SENDER.create(teamRequest, ADMIN_USERNAME, ADMIN_PASSWORD)));

        final String userName = name + "User";
        addWorkUnit(userName);
        final UserRequest userRequest =
            new UserRequest(userName, userName, PASSKEY, Category.NVIDIA_GPU.toString(), null, null, hardware.id(), team.id(), false);
        final User user = UserResponseParser.create(created(USER_REQUEST_SENDER.create(userRequest, ADMIN_USERNAME, ADMIN_PASSWORD)));

        return new TestCompetitor(hardware, team, user);
    }

    // Only a user that has completed a work unit can be created, so one is added to the stubbed Folding@Home endpoint
    private static void addWorkUnit(final String userName) throws FoldingRestException {
        final HttpRequest request = HttpRequest.newBuilder()
            .POST(HttpRequest.BodyPublishers.noBody())
            .uri(URI.create(String.format("%s/bonus?user=%s&passkey=%s&units=1", FOLDING_URL, userName, PASSKEY)))
            .header(RestHeader.CONTENT_TYPE.headerName(), ContentType.JSON.contentTypeValue())
            .build();

        try {
            created(RestUtilConstants.HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString()));
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FoldingRestException("Error adding a work unit for user " + userName, e);
        } catch (final IOException e) {
            throw new FoldingRestException("Error adding a work unit for user " + userName, e);
        }
    }

    private static HttpResponse<String> created(final HttpResponse<String> response) {
        assertThat(response.statusCode())
            .as("Did not receive a 201_CREATED HTTP response: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_CREATED);
        return response;
    }

    /**
     * Adds the stats of an update of the {@code Team Competition}. They are a running total, which starts again each month.
     *
     * @param utcTimestamp     the time of the update
     * @param points           the points so far this month
     * @param multipliedPoints the multiplied points so far this month
     * @param units            the units so far this month
     * @throws SQLException thrown if an error occurs connecting to the database
     */
    public void addStats(final LocalDateTime utcTimestamp, final long points, final long multipliedPoints, final int units) throws SQLException {
        try (final Connection connection = connectToDatabase();
            final PreparedStatement statement = connection.prepareStatement("INSERT INTO user_tc_stats_hourly VALUES (?, ?, ?, ?, ?);")) {
            statement.setInt(1, user.id());
            statement.setObject(2, utcTimestamp);
            statement.setLong(3, points);
            statement.setLong(4, multipliedPoints);
            statement.setInt(5, units);
            statement.executeUpdate();
        }
    }

    /**
     * Requests a change of the {@link User}'s live stats link, and sets when that was.
     *
     * @param utcTimestamp when the change was requested
     * @throws FoldingRestException thrown if an error occurs connecting to the REST API
     * @throws SQLException         thrown if an error occurs connecting to the database
     */
    public void requestChange(final LocalDateTime utcTimestamp) throws FoldingRestException, SQLException {
        created(USER_CHANGE_REQUEST_SENDER.create(
            new UserChangeRequest(user.id(), PASSKEY, user.foldingUserName(), PASSKEY, "https://www.google.com", hardware.id(), true)));

        try (final Connection connection = connectToDatabase();
            final PreparedStatement statement = connection.prepareStatement(
                "UPDATE user_changes SET created_utc_timestamp = ?, updated_utc_timestamp = ? WHERE user_id = ?;")) {
            statement.setObject(1, utcTimestamp);
            statement.setObject(2, utcTimestamp);
            statement.setInt(3, user.id());
            statement.executeUpdate();
        }
    }

    /**
     * Deletes the {@link User}, {@link Team} and {@link Hardware}, and everything that was added for them.
     *
     * @throws FoldingRestException thrown if an error occurs connecting to the REST API
     */
    public void delete() throws FoldingRestException {
        deleted(USER_REQUEST_SENDER.delete(user.id(), ADMIN_USERNAME, ADMIN_PASSWORD));
        deleted(TEAM_REQUEST_SENDER.delete(team.id(), ADMIN_USERNAME, ADMIN_PASSWORD));
        deleted(HARDWARE_REQUEST_SENDER.delete(hardware.id(), ADMIN_USERNAME, ADMIN_PASSWORD));
    }

    /**
     * Deletes the {@link Hardware} with the given name.
     *
     * @param hardwareName the name of the {@link Hardware}
     * @throws FoldingRestException thrown if an error occurs connecting to the REST API
     */
    public static void deleteHardware(final String hardwareName) throws FoldingRestException {
        final Hardware hardware = Objects.requireNonNull(HardwareResponseParser.get(HARDWARE_REQUEST_SENDER.get(hardwareName)));
        deleted(HARDWARE_REQUEST_SENDER.delete(hardware.id(), ADMIN_USERNAME, ADMIN_PASSWORD));
    }

    private static void deleted(final HttpResponse<Void> response) {
        assertThat(response.statusCode())
            .as("Did not receive a 200_OK HTTP response for: %s", response.uri())
            .isEqualTo(HttpURLConnection.HTTP_OK);
    }

    private static Connection connectToDatabase() throws SQLException {
        return DriverManager.getConnection(JDBC_URL, "folding_user", "shroot");
    }
}
