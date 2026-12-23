package top.supercoder.scplatform;

import static org.assertj.core.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import top.supercoder.scplatform.coordination.domain.Coordination;
import top.supercoder.scplatform.coordination.domain.Coordination.Link;
import top.supercoder.scplatform.shared.domain.BusinessException;

class CoordinationDomainTests {
  @Test
  void deliveryRequiresAcceptedLinkAndTheCurrentlyPublishedRevision() {
    Link link =
        new Link(
            "link",
            "root",
            "project",
            "owner",
            "title",
            "brief",
            "ACCEPTED",
            "child",
            2,
            "owner",
            "time");
    assertThatCode(() -> link.requireAdopted(2)).doesNotThrowAnyException();
    assertThatThrownBy(() -> link.requireAdopted(3)).isInstanceOf(BusinessException.class);
    assertThatThrownBy(() -> link.requireAdopted(0)).isInstanceOf(BusinessException.class);
    assertThatThrownBy(link::requirePending).isInstanceOf(BusinessException.class);
  }

  @Test
  void confirmationsRequireAllResponsiblePeopleAndTheExpectedRevision() {
    assertThatThrownBy(
            () ->
                Coordination.requireCompleteConfirmations(
                    List.of("parent", "child"), List.of("parent")))
        .isInstanceOf(BusinessException.class);
    assertThatCode(
            () ->
                Coordination.requireCompleteConfirmations(
                    List.of("parent", "child"), List.of("parent", "child")))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> Coordination.requireRevision(1, 2))
        .isInstanceOf(BusinessException.class);
  }
}
