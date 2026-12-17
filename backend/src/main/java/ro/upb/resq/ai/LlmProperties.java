package ro.upb.resq.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** Configurarea integrării LLM din backend (cheia API doar din variabilă de mediu). */
@Component
@ConfigurationProperties(prefix = "resq.llm")
public class LlmProperties {

    private String anthropicApiKey = "";
    private String anthropicBaseUrl = "https://api.anthropic.com";
    private String model = "claude-3-5-haiku-20241022";
    private Duration connectTimeout = Duration.ofSeconds(2);
    private Duration readTimeout = Duration.ofSeconds(15);
    private int maxTokens = 800;
    private int bugetZilnicApeluri = 200;
    private int limitaPeMinutUtilizator = 15;

    public boolean areCheieAnthropic() {
        return anthropicApiKey != null && !anthropicApiKey.isBlank();
    }

    public String getAnthropicApiKey() {
        return anthropicApiKey;
    }

    public void setAnthropicApiKey(String anthropicApiKey) {
        this.anthropicApiKey = anthropicApiKey == null ? "" : anthropicApiKey.trim();
    }

    public String getAnthropicBaseUrl() {
        return anthropicBaseUrl;
    }

    public void setAnthropicBaseUrl(String anthropicBaseUrl) {
        this.anthropicBaseUrl = anthropicBaseUrl;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getReadTimeout() {
        return readTimeout;
    }

    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }

    public int getBugetZilnicApeluri() {
        return bugetZilnicApeluri;
    }

    public void setBugetZilnicApeluri(int bugetZilnicApeluri) {
        this.bugetZilnicApeluri = bugetZilnicApeluri;
    }

    public int getLimitaPeMinutUtilizator() {
        return limitaPeMinutUtilizator;
    }

    public void setLimitaPeMinutUtilizator(int limitaPeMinutUtilizator) {
        this.limitaPeMinutUtilizator = limitaPeMinutUtilizator;
    }
}
