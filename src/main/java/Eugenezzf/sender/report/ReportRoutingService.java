package Eugenezzf.sender.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import Eugenezzf.sender.delivery.DeliveryChannel;
import Eugenezzf.sender.delivery.dto.DeliveryTarget;

@Service 
public class ReportRoutingService {
    private final Map<String, List<DeliveryTarget>> routes;

    public ReportRoutingService(){
        List<DeliveryTarget> report2Targets = new ArrayList<>();

        for (int i = 10; i <= 20; i++) {
            report2Targets.add(new DeliveryTarget(
                    "User" + i,
                    DeliveryChannel.BITRIX24,
                    String.valueOf(100 + i)
            ));
        }

        this.routes = Map.of(
                "Отчёт 1", List.of(
                        new DeliveryTarget("User1", DeliveryChannel.EMAIL, "user1@example.test"),
                        new DeliveryTarget("User1", DeliveryChannel.BITRIX24, "101"),
                        new DeliveryTarget("User2", DeliveryChannel.EMAIL, "user2@example.test"),
                        new DeliveryTarget("User2", DeliveryChannel.BITRIX24, "102")
                ),
                "Отчёт 2", List.copyOf(report2Targets),
                "Отчёт 3", List.of(
                        new DeliveryTarget("User1", DeliveryChannel.EMAIL, "user1@example.test"),
                        new DeliveryTarget("User1", DeliveryChannel.BITRIX24, "101"),
                        new DeliveryTarget("User3", DeliveryChannel.EMAIL, "user3@example.test"),
                        new DeliveryTarget("User3", DeliveryChannel.BITRIX24, "103")
                )
        );
    }
    public List<DeliveryTarget> resolveTargets(String reportName) {
        return routes.getOrDefault(reportName.strip(), List.of());
    }
}
