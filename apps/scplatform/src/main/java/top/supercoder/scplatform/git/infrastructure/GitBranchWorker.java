package top.supercoder.scplatform.git.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import top.supercoder.scplatform.git.application.GitBranchService;

@Component
@ConditionalOnProperty(
    name = "supercoder.git.worker-enabled",
    havingValue = "true",
    matchIfMissing = true)
public class GitBranchWorker {
  private static final Logger LOG = LoggerFactory.getLogger(GitBranchWorker.class);
  private final GitBranchService branches;

  public GitBranchWorker(GitBranchService branches) {
    this.branches = branches;
  }

  @Scheduled(fixedDelayString = "${supercoder.git.poll-interval-ms:1500}", initialDelay = 1500)
  public void process() {
    for (String issueId : branches.pending()) {
      try {
        branches.process(issueId);
      } catch (RuntimeException exception) {
        LOG.warn("Git branch job {} will be checked again after its lease expires", issueId);
      }
    }
  }
}
