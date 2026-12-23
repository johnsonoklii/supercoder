package top.supercoder.scplatform.git.application;

public interface GitSecrets {
  String encrypt(String token, String projectId);

  String decrypt(String encrypted, String projectId);
}
