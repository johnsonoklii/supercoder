package top.supercoder.scplatform.git.infrastructure;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("supercoder.git")
public record GitProperties(
    @DefaultValue("") String credentialKey,
    @DefaultValue("https://api.github.com") URI githubApiUrl) {}
