package Eugenezzf.sender.worker;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import Eugenezzf.sender.delivery.ChannelSender;
import Eugenezzf.sender.delivery.DeliveryChannel;
import Eugenezzf.sender.delivery.dto.DeliveryRequest;
import Eugenezzf.sender.delivery.dto.DeliveryResult;
import Eugenezzf.sender.queue.DeliveryRepository;
import Eugenezzf.sender.queue.dto.DeliveryTask;


@Component 
public class DeliveryWorker {
    private static final Logger log = LoggerFactory.getLogger(DeliveryWorker.class);


    private final DeliveryRepository deliveryRepository;
    private final Map<DeliveryChannel, ChannelSender> senders;
    private final int maxAttempts;
    private final long retryDelaySeconds;

    public DeliveryWorker(
            DeliveryRepository deliveryRepository,
            List<ChannelSender> channelSenders,
            @Value("${sender.worker.max-attempts:3}") int maxAttempts,
            @Value("${sender.worker.retry-delay-seconds:5}") long retryDelaySeconds
    ) {
        this.deliveryRepository = deliveryRepository;
        this.senders = channelSenders.stream()
                .collect(Collectors.toMap(ChannelSender::channel, Function.identity()));
        this.maxAttempts = maxAttempts;
        this.retryDelaySeconds = retryDelaySeconds;
    }

    @Scheduled(fixedDelayString = "${sender.worker.poll-interval-ms:2000}")
    public void processQueue() {
        while (true) {
            Optional<DeliveryTask> next = deliveryRepository.claimNextDueDelivery();
            if (next.isEmpty()) {
                return;
            }
            handle(next.get());
        }
    }

     private void handle(DeliveryTask task) {
        try {
            ChannelSender sender = senders.get(task.channel());
            if (sender == null) {
                throw new IllegalStateException("Не найден отправитель для канала: " + task.channel());
            }
            byte[] xlsxContent = Files.readAllBytes(Path.of(task.artifactPath()));
            DeliveryResult result = sender.send(new DeliveryRequest(
                    task.destination(),
                    task.reportName(),
                    xlsxContent
            ));
            deliveryRepository.markSent(task.id(), task.runId(), result.externalReference());
            log.info("Доставлено: runId={}, user={}, channel={}, ref={}",
                    task.runId(), task.recipientUser(), task.channel(), result.externalReference());
        } catch (Exception exception) {
            String message = exception.getMessage() != null
                    ? exception.getMessage()
                    : exception.getClass().getSimpleName();
            if (message.length() > 500) {
                message = message.substring(0, 500);
            }
            long delaySeconds = retryDelaySeconds * task.attemptCount();
            Instant nextAttemptAt = Instant.now().plusSeconds(delaySeconds);
            deliveryRepository.markFailure(
                    task.id(),
                    task.runId(),
                    task.attemptCount(),
                    maxAttempts,
                    message,
                    nextAttemptAt
            );
            log.warn("Ошибка доставки (попытка {}/{}): runId={}, user={}, channel={}, error={}",
                    task.attemptCount(), maxAttempts, task.runId(),
                    task.recipientUser(), task.channel(), message);
        }
    }

}
