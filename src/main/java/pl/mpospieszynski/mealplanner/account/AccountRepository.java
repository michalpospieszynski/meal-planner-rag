package pl.mpospieszynski.mealplanner.account;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AccountRepository {

    private final JdbcClient jdbcClient;

    AccountRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * Nowe konto czeka na zatwierdzenie, a istniejące zachowuje status, chyba że {@code approved}.
     *
     * @return czy konto jest nowe
     */
    boolean save(String issuer, String subject, String email, boolean emailVerified, String name, boolean approved) {
        return jdbcClient.sql("""
                        insert into app_user (issuer, subject, email, email_verified, name, status)
                        values (:issuer, :subject, :email, :emailVerified, :name,
                                case when :approved then 'APPROVED' else 'PENDING' end)
                        on conflict (issuer, subject) do update
                        set email = excluded.email,
                            email_verified = excluded.email_verified,
                            name = excluded.name,
                            status = case when :approved then 'APPROVED' else app_user.status end
                        returning old.id is null
                        """)
                .param("issuer", issuer)
                .param("subject", subject)
                .param("email", email)
                .param("emailVerified", emailVerified)
                .param("name", name)
                .param("approved", approved)
                .query(Boolean.class)
                .single();
    }

    Optional<Account> find(String issuer, String subject) {
        return jdbcClient.sql("""
                        select id, name, email, email_verified, status, created_at
                        from app_user
                        where issuer = :issuer and subject = :subject
                        """)
                .param("issuer", issuer)
                .param("subject", subject)
                .query(Account.class)
                .optional();
    }

    /** Najpierw konta czekające na decyzję, potem od najnowszych. */
    List<Account> findAll() {
        return jdbcClient.sql("""
                        select id, name, email, email_verified, status, created_at
                        from app_user
                        order by status = 'PENDING' desc, created_at desc, id desc
                        """)
                .query(Account.class)
                .list();
    }

    /** Własne przepisy i preferencje kasują klucze obce w bazie. */
    void delete(String issuer, String subject) {
        jdbcClient.sql("delete from app_user where issuer = :issuer and subject = :subject")
                .param("issuer", issuer)
                .param("subject", subject)
                .update();
    }

    boolean updateStatus(long id, AccountStatus status) {
        return jdbcClient.sql("update app_user set status = :status where id = :id")
                .param("status", status.name())
                .param("id", id)
                .update() == 1;
    }
}
