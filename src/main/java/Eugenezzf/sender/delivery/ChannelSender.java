package Eugenezzf.sender.delivery;

import Eugenezzf.sender.delivery.dto.DeliveryRequest;
import Eugenezzf.sender.delivery.dto.DeliveryResult;

public interface ChannelSender {

    DeliveryChannel channel();

    DeliveryResult send(DeliveryRequest request);
}