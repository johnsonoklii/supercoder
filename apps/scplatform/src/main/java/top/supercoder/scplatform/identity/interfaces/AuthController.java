package top.supercoder.scplatform.identity.interfaces;

import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.identity.application.IdentityService;
import top.supercoder.scplatform.identity.application.IdentityService.Profile;

@RestController
@RequestMapping("/api")
public class AuthController {
  private final IdentityService identity;
  private final SecurityContextRepository contexts;

  public AuthController(IdentityService identity, SecurityContextRepository contexts) {
    this.identity = identity;
    this.contexts = contexts;
  }

  public record Credentials(
      @NotBlank @Size(max = 254) String email,
      @NotBlank @Size(max = 72) String password,
      @Size(max = 80) String displayName) {}

  @GetMapping("/health")
  Map<String, String> health() {
    return Map.of("status", "ok");
  }

  @GetMapping("/auth/csrf")
  Map<String, String> csrf(CsrfToken token) {
    return Map.of("token", token.getToken());
  }

  @GetMapping("/auth/me")
  Profile me(Authentication authentication) {
    return identity.profile(authentication.getName());
  }

  @PostMapping("/auth/register")
  @ResponseStatus(HttpStatus.CREATED)
  Profile register(
      @Valid @RequestBody Credentials request,
      HttpServletRequest servletRequest,
      HttpServletResponse response) {
    Profile profile = identity.register(request.email(), request.password(), request.displayName());
    signIn(profile.id(), servletRequest, response);
    return profile;
  }

  @PostMapping("/auth/login")
  Profile login(
      @Valid @RequestBody Credentials request,
      HttpServletRequest servletRequest,
      HttpServletResponse response) {
    Profile profile = identity.login(request.email(), request.password());
    signIn(profile.id(), servletRequest, response);
    return profile;
  }

  private void signIn(String userId, HttpServletRequest request, HttpServletResponse response) {
    if (request.getSession(false) == null) request.getSession(true);
    else request.changeSessionId();
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of()));
    SecurityContextHolder.setContext(context);
    contexts.saveContext(context, request, response);
    CookieCsrfTokenRepository.withHttpOnlyFalse().saveToken(null, request, response);
  }
}
