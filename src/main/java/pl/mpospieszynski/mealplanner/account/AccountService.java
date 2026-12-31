package pl.mpospieszynski.mealplanner.account;

import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final AccountNotifier accountNotifier;
    private final String adminEmail;

    AccountService(
            AccountRepository accountRepository,
            AccountNotifier accountNotifier,
            @Value("${mealplanner.admin-email}") String adminEmail) {
        this.accountRepository = accountRepository;
        this.accountNotifier = accountNotifier;
        this.adminEmail = adminEmail.strip();
    }

    /**
     * Zapisuje konto przy logowaniu. Konto administratora jest od razu zatwierdzone, ale tylko z potwierdzonym adresem,
     * bo przy rejestracji hasłem każdy może wpisać cudzy. O nowym koncie, które czeka, administrator dostaje e-mail.
     */
    public void signIn(OidcUser user) {
        boolean emailVerified = Boolean.TRUE.equals(user.getEmailVerified());
        boolean approved = hasAdminEmail(user);
        boolean created = accountRepository.save(
                user.getIssuer().toString(), user.getSubject(), user.getEmail(),
                emailVerified, user.getFullName(), approved);
        if (created && !approved) {
            accountNotifier.accountIsWaiting(user.getFullName(), user.getEmail(), emailVerified);
        }
    }

    boolean isAdmin(OidcUser user) {
        return hasAdminEmail(user) && isApproved(user);
    }

    private boolean hasAdminEmail(OidcUser user) {
        return Boolean.TRUE.equals(user.getEmailVerified())
                && !adminEmail.isEmpty()
                && adminEmail.equalsIgnoreCase(user.getEmail());
    }

    /** Pyta bazę przy każdym żądaniu, więc odebranie dostępu działa od razu, bez czekania na koniec sesji. */
    boolean isApproved(OidcUser user) {
        return find(user).filter(account -> account.status() == AccountStatus.APPROVED).isPresent();
    }

    /** Id zalogowanej osoby w naszej bazie. Tylko stąd wiemy, czyje przepisy pokazać. */
    public long getId(OidcUser user) {
        return find(user).orElseThrow().id();
    }

    /** Usuwa dane tylko z naszej bazy. Konto u dostawcy zostaje, więc kolejne logowanie utworzy u nas nowe. */
    void delete(OidcUser user) {
        accountRepository.delete(user.getIssuer().toString(), user.getSubject());
    }

    Optional<Account> find(OidcUser user) {
        return accountRepository.find(user.getIssuer().toString(), user.getSubject());
    }
}
