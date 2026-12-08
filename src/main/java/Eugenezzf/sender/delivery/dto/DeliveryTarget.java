package Eugenezzf.sender.delivery.dto;

import Eugenezzf.sender.delivery.DeliveryChannel;

public record DeliveryTarget(
        String recipientUser,
        DeliveryChannel channel,
        String destination
) {
}
