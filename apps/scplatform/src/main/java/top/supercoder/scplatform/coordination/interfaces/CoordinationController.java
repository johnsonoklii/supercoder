package top.supercoder.scplatform.coordination.interfaces;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.coordination.application.CoordinationDeliveryService;
import top.supercoder.scplatform.coordination.application.CoordinationDeliveryService.*;
import top.supercoder.scplatform.coordination.application.CoordinationService;
import top.supercoder.scplatform.coordination.application.CoordinationService.*;
import top.supercoder.scplatform.coordination.domain.Coordination.*;
import top.supercoder.scplatform.task.domain.TaskRepository.Message;

@RestController
@RequestMapping("/api")
public class CoordinationController {
  @PostMapping("/coordination-notices/read-all")
  void readAll(Authentication auth) {
    service.readAllNotices(auth.getName());
  }

  private final CoordinationService service;
  private final CoordinationDeliveryService deliveries;

  public CoordinationController(
      CoordinationService service, CoordinationDeliveryService deliveries) {
    this.service = service;
    this.deliveries = deliveries;
  }

  @GetMapping("/workspaces/{workspaceId}/coordination")
  Index index(Authentication auth, @PathVariable String workspaceId) {
    return service.index(auth.getName(), workspaceId);
  }

  @GetMapping("/coordination/{id}")
  View get(Authentication auth, @PathVariable String id) {
    return service.get(auth.getName(), id);
  }

  @PostMapping("/coordination/{id}/status")
  void status(Authentication auth, @PathVariable String id, @Valid @RequestBody StatusInput input) {
    service.changeStatus(auth.getName(), id, input);
  }

  @PostMapping("/coordination/{id}/requests")
  Link request(
      Authentication auth, @PathVariable String id, @Valid @RequestBody RequestInput input) {
    return service.request(auth.getName(), id, input);
  }

  @PostMapping("/coordination-requests/{id}/accept")
  Link accept(Authentication auth, @PathVariable String id, @Valid @RequestBody AcceptInput input) {
    return service.accept(auth.getName(), id, input);
  }

  @PostMapping("/coordination-requests/{id}/reject")
  void reject(Authentication auth, @PathVariable String id, @Valid @RequestBody ReasonInput input) {
    service.reject(auth.getName(), id, input);
  }

  @PostMapping("/coordination/{id}/links/{linkId}/cancel")
  void cancel(
      Authentication auth,
      @PathVariable String id,
      @PathVariable String linkId,
      @Valid @RequestBody ReasonInput input) {
    service.cancel(auth.getName(), id, linkId, input);
  }

  @PostMapping("/coordination/{id}/baselines")
  Baseline draft(
      Authentication auth, @PathVariable String id, @Valid @RequestBody BaselineInput input) {
    return service.draft(auth.getName(), id, input);
  }

  @PostMapping("/coordination/{id}/confirm")
  void confirm(
      Authentication auth, @PathVariable String id, @Valid @RequestBody RevisionInput input) {
    service.confirm(auth.getName(), id, input.revision());
  }

  @PostMapping("/coordination/{id}/publish")
  void publish(
      Authentication auth, @PathVariable String id, @Valid @RequestBody RevisionInput input) {
    service.publish(auth.getName(), id, input.revision());
  }

  @GetMapping("/coordination/{id}/messages")
  List<Message> messages(
      Authentication auth, @PathVariable String id, @RequestParam(defaultValue = "0") long before) {
    return service.messages(auth.getName(), id, before);
  }

  @PostMapping("/coordination/{id}/messages")
  Message send(Authentication auth, @PathVariable String id, @Valid @RequestBody SendInput input) {
    return service.send(auth.getName(), id, input);
  }

  @PostMapping("/coordination/{id}/finish")
  void finish(Authentication auth, @PathVariable String id, @Valid @RequestBody FinishInput input) {
    service.finish(auth.getName(), id, input);
  }

  @GetMapping("/issues/{id}/coordination")
  Context context(Authentication auth, @PathVariable String id) {
    return deliveries.context(auth.getName(), id);
  }

  @PostMapping("/issues/{id}/coordination/adopt")
  void adopt(
      Authentication auth, @PathVariable String id, @Valid @RequestBody RevisionInput input) {
    deliveries.adopt(auth.getName(), id, input.revision());
  }

  @PostMapping("/issues/{id}/coordination/deliveries")
  Delivery deliver(
      Authentication auth, @PathVariable String id, @Valid @RequestBody DeliveryInput input) {
    return deliveries.deliver(auth.getName(), id, input);
  }

  @PostMapping("/coordination/{id}/deliveries/{deliveryId}/review")
  void review(
      Authentication auth,
      @PathVariable String id,
      @PathVariable String deliveryId,
      @Valid @RequestBody ReviewInput input) {
    deliveries.review(auth.getName(), id, deliveryId, input);
  }

  @GetMapping("/coordination-notices")
  List<NoticeView> notices(
      Authentication auth, @RequestParam(required = false) String workspaceId) {
    return service.notices(auth.getName(), workspaceId);
  }

  @PostMapping("/coordination-notices/{id}/read")
  void read(Authentication auth, @PathVariable String id) {
    service.readNotice(auth.getName(), id);
  }
}
