package com.zim.quine.platform;

import com.zim.identity.application.handler.CreatePlatformAdminHandler;
import com.zim.identity.domain.model.PlatformAdmin;
import com.zim.identity.domain.repository.PlatformAdminRepository;
import com.zim.identity.domain.valueobject.IdentitySubject;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PlatformAdminBootstrapTest {

  private final List<PlatformAdmin> saved = new ArrayList<>();
  private final PlatformAdminRepository admins = new PlatformAdminRepository() {
    @Override
    public void save(PlatformAdmin admin) {
      saved.add(admin);
    }

    @Override
    public Optional<PlatformAdmin> findBySubject(IdentitySubject subject) {
      return saved.stream().filter(a -> a.subject().equals(subject)).findFirst();
    }
  };

  @Test
  void shouldDeclareTheAdminOnce() {
    var bootstrap = bootstrap(
        new CreatePlatformAdminHandler(admins, Instant::now),
        admins, "sub-1", "admin@example.com");

    run(bootstrap);
    run(bootstrap);

    assertThat(saved).hasSize(1);
  }

  @Test
  void shouldStartWhenAnotherInstanceWonTheRace() {
    CreatePlatformAdminHandler handler = conflicting();
    PlatformAdminRepository winner = mock(PlatformAdminRepository.class);
    when(winner.findBySubject(any()))
        .thenReturn(Optional.of(mock(PlatformAdmin.class)));

    run(bootstrap(handler, winner, "sub-1", "admin@example.com"));
  }

  @Test
  void shouldSayWhyWhenTheEmailBelongsToAnotherAccount() {
    assertThatThrownBy(() -> run(bootstrap(
        conflicting(), admins, "sub-2", "admin@example.com")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("already belongs to another account");
  }

  @Test
  void shouldRefuseHalfAConfiguration() {
    assertThatThrownBy(() -> run(bootstrap(
        mock(CreatePlatformAdminHandler.class), admins, "sub-1", "")))
        .isInstanceOf(IllegalStateException.class);
  }

  private static CreatePlatformAdminHandler conflicting() {
    CreatePlatformAdminHandler handler = mock(CreatePlatformAdminHandler.class);
    doThrow(new DataIntegrityViolationException("duplicate"))
        .when(handler).handle(any(), any());
    return handler;
  }

  private static PlatformAdminBootstrap bootstrap(
      CreatePlatformAdminHandler handler,
      PlatformAdminRepository repository,
      String subject,
      String email
  ) {
    return new PlatformAdminBootstrap(handler, repository, subject, email);
  }

  private static void run(PlatformAdminBootstrap bootstrap) {
    bootstrap.run(new DefaultApplicationArguments());
  }
}
