package top.supercoder.scplatform.collaboration.application;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.activity.application.ActivityService;
import top.supercoder.scplatform.activity.domain.Activity.ResourceKind;
import top.supercoder.scplatform.collaboration.domain.Collaboration.*;
import top.supercoder.scplatform.collaboration.domain.CollaborationRepository;
import top.supercoder.scplatform.identity.application.IdentityService;
import top.supercoder.scplatform.identity.domain.Email;
import top.supercoder.scplatform.shared.domain.BusinessException;

@Service
@Transactional(readOnly = true)
public class InvitationService {
  private final CollaborationRepository repository;
  private final AccessService access;
  private final IdentityService identity;
  private final ActivityService activities;

  public InvitationService(
      CollaborationRepository repository,
      AccessService access,
      IdentityService identity,
      ActivityService activities) {
    this.repository = repository;
    this.access = access;
    this.identity = identity;
    this.activities = activities;
  }

  public record View(
      String id,
      String workspaceId,
      String workspaceName,
      String email,
      String expiresAt,
      String acceptedAt,
      boolean revoked) {
    static View from(Invitation invitation) {
      return new View(
          invitation.id(),
          invitation.workspaceId(),
          invitation.workspaceName(),
          invitation.email(),
          invitation.expiresAt(),
          invitation.acceptedAt(),
          invitation.revoked());
    }
  }

  public record Created(String id, String token, String email, String expiresAt) {}

  @Transactional
  public Created create(String userId, String workspaceId, String rawEmail) {
    Workspace workspace = access.lockWorkspace(workspaceId, userId);
    access.workspaceAdmin(workspaceId, userId);
    String email = new Email(rawEmail).value();
    if (repository.workspaceMembers(workspaceId).stream()
        .anyMatch(member -> member.email().equals(email)))
      throw BusinessException.conflict("该用户已是工作空间成员");
    byte[] random = new byte[32];
    new SecureRandom().nextBytes(random);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    Invitation invitation =
        new Invitation(
            UUID.randomUUID().toString(),
            workspaceId,
            workspace.name(),
            email,
            hash(token),
            userId,
            Instant.now().plus(7, ChronoUnit.DAYS).toString(),
            Instant.now().toString(),
            null,
            false);
    repository.saveInvitation(invitation);
    activities.record(
        userId,
        ResourceKind.WORKSPACE,
        workspaceId,
        "INVITATION_CREATED",
        email,
        "生成空间邀请",
        List.of());
    return new Created(invitation.id(), token, email, invitation.expiresAt());
  }

  public List<View> list(String userId, String workspaceId) {
    access.workspaceAdmin(workspaceId, userId);
    return repository.invitations(workspaceId).stream().map(View::from).toList();
  }

  public List<View> pending(String userId) {
    return repository.invitationsForEmail(identity.profile(userId).email()).stream()
        .filter(invitation -> Instant.parse(invitation.expiresAt()).isAfter(Instant.now()))
        .map(View::from)
        .toList();
  }

  public View preview(String userId, String token) {
    Invitation invitation =
        repository.invitationByHash(hash(token)).orElseThrow(BusinessException::missing);
    invitation.requireUsable(identity.profile(userId).email());
    return View.from(invitation);
  }

  @Transactional
  public Map<String, String> accept(String userId, String id) {
    Invitation invitation = repository.invitation(id).orElseThrow(BusinessException::missing);
    repository.lockWorkspace(invitation.workspaceId());
    invitation = repository.invitation(id).orElseThrow(BusinessException::missing);
    invitation.requireUsable(identity.profile(userId).email());
    if (repository.workspace(invitation.workspaceId(), userId).isEmpty())
      repository.saveWorkspaceMember(invitation.workspaceId(), userId, Role.MEMBER);
    repository.acceptInvitation(id, Instant.now().toString());
    activities.record(
        userId,
        ResourceKind.WORKSPACE,
        invitation.workspaceId(),
        "INVITATION_ACCEPTED",
        userId,
        "接受空间邀请",
        List.of());
    return Map.of("workspaceId", invitation.workspaceId());
  }

  @Transactional
  public void revoke(String userId, String workspaceId, String id) {
    access.lockWorkspace(workspaceId, userId);
    access.workspaceAdmin(workspaceId, userId);
    Invitation invitation = repository.invitation(id).orElseThrow(BusinessException::missing);
    if (!workspaceId.equals(invitation.workspaceId())) throw BusinessException.missing();
    repository.revokeInvitation(workspaceId, id);
    activities.record(
        userId,
        ResourceKind.WORKSPACE,
        workspaceId,
        "INVITATION_REVOKED",
        invitation.email(),
        "撤销空间邀请",
        List.of());
  }

  private static String hash(String token) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException(error);
    }
  }
}
