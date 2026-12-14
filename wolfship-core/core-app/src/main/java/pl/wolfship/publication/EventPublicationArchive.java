package pl.wolfship.publication;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class EventPublicationArchive {

    private static final String PUBLICATION_COLUMNS = """
            id, listener_id, event_type, serialized_event, publication_date,
            completion_date, status, completion_attempts, last_resubmission_date""";

    private static final String MOVE_EXHAUSTED_TO_ARCHIVE = """
            WITH exhausted AS (
                DELETE FROM event_publication
                WHERE status = 'FAILED' AND completion_attempts >= ?
                RETURNING %1$s
            )
            INSERT INTO event_publication_archive (%1$s, archived_at)
            SELECT %1$s, ? FROM exhausted
            RETURNING id, listener_id, event_type, completion_attempts
            """.formatted(PUBLICATION_COLUMNS);

    private final JdbcTemplate jdbcTemplate;

    public List<ArchivedPublication> archiveExhausted(int maxAttempts, Instant archivedAt) {
        return jdbcTemplate.query(MOVE_EXHAUSTED_TO_ARCHIVE,
                (resultSet, rowNumber) -> toArchivedPublication(resultSet),
                maxAttempts, Timestamp.from(archivedAt));
    }

    private ArchivedPublication toArchivedPublication(ResultSet resultSet) throws SQLException {
        return new ArchivedPublication(
                resultSet.getObject("id", UUID.class),
                resultSet.getString("listener_id"),
                resultSet.getString("event_type"),
                resultSet.getInt("completion_attempts"));
    }
}
