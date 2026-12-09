package Eugenezzf.sender.delivery;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import Eugenezzf.sender.delivery.dto.DeliveryRequest;
import Eugenezzf.sender.delivery.dto.DeliveryResult;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

@Service 
public class EmailChannelSender implements ChannelSender{
    private static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final boolean mockEnabled;
    private final boolean failEmail;


    public EmailChannelSender(
            JavaMailSender mailSender,
            @Value("${sender.mail.from:reports@example.test}") String fromAddress,
            @Value("${sender.mock.enabled:false}") boolean mockEnabled,
            @Value("${sender.mock.fail-email:false}") boolean failEmail
    ) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
        this.mockEnabled = mockEnabled;
        this.failEmail = failEmail;
    }

    @Override
    public DeliveryChannel channel() {
        return DeliveryChannel.EMAIL;
    }

    @Override
    public DeliveryResult send(DeliveryRequest request) {
        if (mockEnabled) {
            if (failEmail) {
                throw new IllegalStateException("Mock SMTP error: 451 почтовый сервер недоступен");
            }
            return new DeliveryResult("mock-email-" + java.util.UUID.randomUUID());
        }
        try{
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message,true,"UTF-8");

            helper.setFrom(fromAddress);
            helper.setTo(request.destination());
            helper.setSubject(request.reportName());
            helper.setText("Во вложении отчёт: " + request.reportName(), false);
            helper.addAttachment(
                    "report.xlsx",
                    new ByteArrayResource(request.xlsxContent()),
                    XLSX_CONTENT_TYPE
            );

            mailSender.send(message);
            return new DeliveryResult(message.getMessageID());
        } catch (MessagingException | MailException exception) {
            throw new IllegalStateException("Ошибка отправки Email: " + exception.getMessage(), exception);
        }
    }
}
