package pl.mpospieszynski.mealplanner.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Tylko dla administratora: pilnuje tego {@link SecurityConfiguration} dla całego {@code /api/admin}. */
@RestController
@RequestMapping("/api/admin/accounts")
class AccountAdminController {

    private final AccountService accountService;
    private final AccountRepository accountRepository;

    AccountAdminController(AccountService accountService, AccountRepository accountRepository) {
        this.accountService = accountService;
        this.accountRepository = accountRepository;
    }

    @GetMapping
    List<Account> accounts() {
        return accountRepository.findAll();
    }

    /** Własnego konta nie można zmienić, żeby administrator nie odebrał dostępu sam sobie. */
    @PutMapping("/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeStatus(
            @PathVariable long id, @Valid @RequestBody StatusChange change, @AuthenticationPrincipal OidcUser admin) {
        if (accountService.find(admin).filter(own -> own.id() == id).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot change your own account");
        }
        if (!accountRepository.updateStatus(id, change.status())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    record StatusChange(@NotNull AccountStatus status) {
    }
}
