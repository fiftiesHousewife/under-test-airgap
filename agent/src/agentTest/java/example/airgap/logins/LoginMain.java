package example.airgap.logins;

import java.util.Collections;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

// Signs in to Spring Security as the user and password given, against one user, explorer, whose password is secret:
// ends normally if the login succeeds, and with Spring Security's exception if it fails. Given a third argument,
// signs in through a subclass that checks the password its own way, as some applications' providers do.
public final class LoginMain {

    private LoginMain() {
    }

    // A provider that compares the password itself
    static final class OwnCheck extends DaoAuthenticationProvider {
        @Override
        protected void additionalAuthenticationChecks(final UserDetails user,
                final UsernamePasswordAuthenticationToken given) {
            if (!("{noop}" + given.getCredentials()).equals(user.getPassword())) {
                throw new BadCredentialsException("not the password");
            }
        }
    }

    public static void main(final String[] arguments) {
        final DaoAuthenticationProvider provider = arguments.length > 2 ? new OwnCheck()
                : new DaoAuthenticationProvider();
        provider.setUserDetailsService(new InMemoryUserDetailsManager(new User("explorer", "{noop}secret",
                Collections.singletonList(new SimpleGrantedAuthority("ALL_FUNCTIONS")))));
        final Authentication signedIn = provider.authenticate(
                new UsernamePasswordAuthenticationToken(arguments[0], arguments[1]));
        if (!signedIn.isAuthenticated()) {
            throw new IllegalStateException("not signed in");
        }
    }
}
