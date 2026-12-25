package ra.demo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hospital_flyway_validate;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect"
})
class FlywaySchemaValidationTest {

    @Autowired
    private DataSource dataSource;

    @Test
    void flywayV1SchemaShouldPassHibernateValidate() throws Exception {
        Set<String> tables = new HashSet<>();
        try (Connection conn = dataSource.getConnection();
             ResultSet rs = conn.getMetaData().getTables(null, null, "%", new String[]{"TABLE"})) {
            while (rs.next()) {
                tables.add(rs.getString("TABLE_NAME").toLowerCase());
            }
        }
        assertTrue(tables.contains("users"));
        assertTrue(tables.contains("medicines"));
        assertTrue(tables.contains("appointment"));
        assertTrue(tables.contains("medical_record"));
        assertTrue(tables.contains("prescribed_medicines"));
        assertTrue(tables.contains("reviews"));
        assertTrue(tables.contains("audit_logs"));
        assertTrue(tables.contains("refresh_token"));
        assertTrue(tables.contains("password_reset_token"));
        assertTrue(tables.contains("specialties"));
        assertTrue(tables.contains("doctor_profiles"));
        assertTrue(tables.contains("patient_profiles"));
        assertTrue(tables.contains("invoices"));
        assertTrue(tables.contains("doctor_schedules"));
        assertTrue(tables.contains("doctor_leaves"));
        assertTrue(tables.contains("suppliers"));
        assertTrue(tables.contains("medicine_batches"));
        assertTrue(tables.contains("stock_transactions"));
        assertTrue(tables.contains("lab_results"));
        assertTrue(tables.contains("medication_reminders"));
        assertTrue(tables.contains("email_notification_logs"));
        assertTrue(tables.contains("notifications"));
    }
}
