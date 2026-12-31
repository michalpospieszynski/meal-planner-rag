package pl.mpospieszynski.mealplanner.account;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AccountRepository {

    private final JdbcClient jdbcClient;

    AccountRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Nowe konto czeka na zatwierdzenie, a istniejące zachowuje status, chyba że {@code approved}. */
    void save(String issuer, String subject, String email, boolean emailVerified, String name, boolean approved) {
        jdbcClient.sql("""
                        insert into app_user (issuer, subject, email, email_verified, name, status)
                        values (:issuer, :subject, :email, :emailVerified, :name,
                                case when :approved then 'APPROVED' else 'PENDING' end)
                        on conflict (issuer, subject) do update
                        set email = excluded.email,
                            email_verified = excluded.email_verified,
                            name = excluded.name,
                            status = case when :approved then 'APPROVED' else app_user.status end
                        """)
                .param("issuer", issuer)
                .param("subject", subject)
                .param("email", email)
                .param("emailVerified", emailVerified)
                .param("name", name)
                .param("approved", approved)
                .update();
    }

    Optional<Account> find(String issuer, String subject) {
        return jdbcClient.sql("select name, email, status from app_user where issuer = :issuer and subject = :subject")
                .param("issuer", issuer)
                .param("subject", subject)
                .query(Account.class)
                .optional();
    }
}
