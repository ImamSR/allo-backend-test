/** Purpose: Async HMAC-SHA256 webhook dispatcher with SSRF re-check & backoff | Caller: Scheduled poller & post-commit hook | Deps: HttpClient, CallbackSecretStore, CallbackUrlValidator | Public API: dispatchPendingAsync, pollAndDispatch | Side Effects: Outbound HTTP POST & DB status update. */
package com.allobank.splitbill.infrastructure.callback;

import com.allobank.splitbill.domain.model.BillGroup;
import com.allobank.splitbill.domain.port.BillGroupRepository;
import com.allobank.splitbill.domain.port.CallbackSecretStore;
import com.allobank.splitbill.domain.port.TransactionCallbackRepository;
import com.allobank.splitbill.domain.port.TransactionCallbackRepository.TransactionCallback;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class TransactionCallbackDispatcher {

    private static final Logger log = LoggerFactory.getLogger(TransactionCallbackDispatcher.class);

    private final TransactionCallbackRepository callbackRepo;
    private final BillGroupRepository groupRepo;
    private final CallbackSecretStore secretStore;
    private final CallbackUrlValidator urlValidator;
    private final HttpClient httpClient;
    private final Duration readTimeout;
    private final int maxAttempts;

    public TransactionCallbackDispatcher(
            TransactionCallbackRepository callbackRepo,
            BillGroupRepository groupRepo,
            CallbackSecretStore secretStore,
            CallbackUrlValidator urlValidator,
            @Value("${app.callback.connect-timeout-ms:3000}") long connectTimeoutMs,
            @Value("${app.callback.read-timeout-ms:5000}") long readTimeoutMs,
            @Value("${app.callback.max-attempts:3}") int maxAttempts
    ) {
        this.callbackRepo = callbackRepo;
        this.groupRepo = groupRepo;
        this.secretStore = secretStore;
        this.urlValidator = urlValidator;
        this.readTimeout = Duration.ofMillis(readTimeoutMs);
        this.maxAttempts = maxAttempts;
        // Redirect.NEVER prevents redirect-to-localhost SSRF bypass
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Async
    public void dispatchPendingAsync() {
        pollAndDispatch();
    }

    @Scheduled(fixedDelayString = "${app.callback.retry-poll-ms:15000}")
    public void pollAndDispatch() {
        List<TransactionCallback> due = callbackRepo.findDuePending(Instant.now(), 20);
        for (TransactionCallback cb : due) {
            deliverOne(cb);
        }
    }

    private void deliverOne(TransactionCallback cb) {
        int attempt = cb.attemptCount() + 1;
        Instant now = Instant.now();
        try {
            // Re-validate right before dispatch to mitigate DNS rebinding
            URI targetUri = urlValidator.validate(cb.targetUrl());
            String timestamp = now.toString();

            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder(targetUri)
                    .timeout(readTimeout)
                    .header("Content-Type", "application/json")
                    .header("X-Event-Id", cb.id().toString())
                    .header("X-Event-Type", cb.eventType())
                    .header("X-Timestamp", timestamp)
                    .POST(HttpRequest.BodyPublishers.ofString(cb.payload(), StandardCharsets.UTF_8));

            groupRepo.findById(cb.groupId())
                    .map(BillGroup::callbackSecretRef)
                    .filter(ref -> ref != null && !ref.isBlank())
                    .flatMap(secretStore::resolve)
                    .ifPresent(secret -> reqBuilder.header("X-Signature-256", "sha256=" + hmacSha256(secret, timestamp + "." + cb.payload())));

            HttpResponse<Void> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.discarding());
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                callbackRepo.markDelivered(cb.id(), attempt, status, Instant.now());
            } else {
                scheduleRetryOrFail(cb, attempt, status, "Non-2xx response: " + status);
            }
        } catch (Exception ex) {
            log.warn("Callback delivery failed for id={} attempt={}: {}", cb.id(), attempt, ex.getMessage());
            scheduleRetryOrFail(cb, attempt, null, ex.getMessage());
        }
    }

    private void scheduleRetryOrFail(TransactionCallback cb, int attempt, Integer httpStatus, String error) {
        String nextStatus = attempt >= maxAttempts ? "FAILED" : "PENDING";
        Instant nextRetry = Instant.now().plusSeconds((long) Math.pow(2, attempt) * 10L);
        callbackRepo.markRetryOrFailed(cb.id(), attempt, nextStatus, httpStatus, error, nextRetry);
    }

    public static String hmacSha256(String secret, String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC-SHA256 signing failed", ex);
        }
    }
}
