package top.supercoder.scplatform;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import top.supercoder.scplatform.collaboration.domain.Collaboration;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Role;
import top.supercoder.scplatform.identity.domain.Email;
import top.supercoder.scplatform.shared.domain.BusinessException;
import top.supercoder.scplatform.task.domain.Issue;
import top.supercoder.scplatform.task.domain.Issue.Status;
import top.supercoder.scplatform.task.domain.TaskPermissions;

class DomainRulesTests {
  @Test
  void emailIsCanonicalAndValidated() {
    assertThat(new Email("  Alice@Example.com ").value()).isEqualTo("alice@example.com");
    assertThatThrownBy(() -> new Email("invalid")).isInstanceOf(BusinessException.class);
  }

  @ParameterizedTest
  @ValueSource(strings = {"A", "1WEB", "WEB-APP", ""})
  void invalidProjectKeysAreRejected(String key) {
    assertThatThrownBy(() -> Collaboration.projectKey(key)).isInstanceOf(BusinessException.class);
  }

  @Test
  void lastAdministratorCannotBeRemovedOrDemoted() {
    assertThatThrownBy(() -> Collaboration.requireAnotherAdmin(Role.ADMIN, Role.MEMBER, 1))
        .isInstanceOf(BusinessException.class);
    assertThatCode(() -> Collaboration.requireAnotherAdmin(Role.ADMIN, Role.MEMBER, 2))
        .doesNotThrowAnyException();
  }

  @Test
  void parentIssueRequiresExplicitAcceptanceAndOneLevelHierarchy() {
    Issue issue = issue(null, Status.IN_REVIEW);
    assertThatThrownBy(() -> issue.requireDirectCompletionAllowed(Status.DONE, 2))
        .isInstanceOf(BusinessException.class);
    assertThatThrownBy(() -> issue.requireAcceptable(2, 1)).isInstanceOf(BusinessException.class);
    assertThatCode(() -> issue.requireAcceptable(2, 0)).doesNotThrowAnyException();
    assertThatThrownBy(() -> issue("parent", Status.READY).requireValidParent("project"))
        .isInstanceOf(BusinessException.class);
    assertThatThrownBy(() -> issue(null, Status.DONE).requireOpenParent())
        .isInstanceOf(BusinessException.class);
    assertThatThrownBy(() -> issue.requireVersion(99)).isInstanceOf(BusinessException.class);
  }

  private Issue issue(String parent, Status status) {
    return new Issue(
        "issue", "project", 1, parent, "Title", "", "", status, null, "", "author", null, null,
        null, false, 0, "", "");
  }

  @Test
  void restoringChildCannotInvalidateCompletedOrArchivedParent() {
    Issue template = issue("parent", Status.READY);
    Issue archivedChild =
        new Issue(
            template.id(),
            template.projectId(),
            template.number(),
            template.parentId(),
            template.title(),
            "",
            "",
            template.status(),
            null,
            "",
            "author",
            null,
            null,
            null,
            true,
            1,
            "",
            "");
    assertThatCode(() -> archivedChild.requireRestorable(issue(null, Status.READY)))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> archivedChild.requireRestorable(issue(null, Status.DONE)))
        .isInstanceOf(BusinessException.class);
    assertThatThrownBy(() -> archivedChild.requireRestorable(archivedChild))
        .isInstanceOf(BusinessException.class);
    assertThatThrownBy(() -> template.requireRestorable(null))
        .isInstanceOf(BusinessException.class);
  }

  @Test
  void taskPermissionsKeepParticipationManagementAndAssignmentSeparate() {
    Issue root = issue(null, Status.READY);
    TaskPermissions unrelated = new TaskPermissions(root, root, "other", false, false);
    assertThatThrownBy(unrelated::requireRead).isInstanceOf(BusinessException.class);
    TaskPermissions member = new TaskPermissions(root, root, "member", false, true);
    assertThatCode(member::requireRead).doesNotThrowAnyException();
    assertThatThrownBy(member::requireManageMembers).isInstanceOf(BusinessException.class);
    assertThatThrownBy(() -> member.requireAssignmentChange("member"))
        .isInstanceOf(BusinessException.class);
    assertThatCode(() -> member.requireAssignmentChange(null)).doesNotThrowAnyException();
    TaskPermissions creator = new TaskPermissions(root, root, "author", false, true);
    assertThat(creator.canManageMembers()).isTrue();
    TaskPermissions admin = new TaskPermissions(root, root, "admin", true, false);
    assertThatCode(admin::requireManageMembers).doesNotThrowAnyException();
  }
}
