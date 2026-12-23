package top.supercoder.scplatform.git.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;
import top.supercoder.scplatform.git.application.GitSecrets;
import top.supercoder.scplatform.shared.domain.BusinessException;

@Component
public class EncryptedGitSecrets implements GitSecrets {
  private final GitProperties properties;
  private final SecureRandom random = new SecureRandom();

  public EncryptedGitSecrets(GitProperties properties) {
    this.properties = properties;
  }

  private SecretKeySpec key() {
    try {
      byte[] bytes = Base64.getDecoder().decode(properties.credentialKey());
      if (bytes.length != 32) throw new IllegalArgumentException();
      return new SecretKeySpec(bytes, "AES");
    } catch (IllegalArgumentException exception) {
      throw BusinessException.invalid("Git 凭证加密密钥未配置，请运行 scripts/init-env.ps1 并重启后端");
    }
  }

  public String encrypt(String token, String projectId) {
    SecretKeySpec secret = key();
    try {
      byte[] nonce = new byte[12];
      random.nextBytes(nonce);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, secret, new GCMParameterSpec(128, nonce));
      cipher.updateAAD(projectId.getBytes(StandardCharsets.UTF_8));
      byte[] ciphertext = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
      byte[] result = Arrays.copyOf(nonce, nonce.length + ciphertext.length);
      System.arraycopy(ciphertext, 0, result, nonce.length, ciphertext.length);
      return Base64.getEncoder().encodeToString(result);
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException("Git 凭证保存失败");
    }
  }

  public String decrypt(String encrypted, String projectId) {
    SecretKeySpec secret = key();
    try {
      byte[] bytes = Base64.getDecoder().decode(encrypted);
      if (bytes.length < 28) throw new IllegalArgumentException();
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE, secret, new GCMParameterSpec(128, bytes, 0, 12));
      cipher.updateAAD(projectId.getBytes(StandardCharsets.UTF_8));
      return new String(cipher.doFinal(bytes, 12, bytes.length - 12), StandardCharsets.UTF_8);
    } catch (GeneralSecurityException | IllegalArgumentException exception) {
      throw BusinessException.invalid("Git 凭证无法解密，请检查加密密钥或重新绑定 Token");
    }
  }
}
