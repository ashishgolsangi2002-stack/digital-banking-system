package com.banking.frauddetectionservice.service;

import java.util.Map;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

@Service
public class FraudDetectionEventConsumer {

	private final FraudDetectionService fraudDetectionService;
	
	/*
	 * Listens to transaction.initiated topic
	 * Every transaction goes through fraud check before completing.
	 * @param payload
	 */
	
	@KafkaListener(topics="transaction.inititated", groupId="fraud-detection-group")
	public void consumeTransactionInitiated(
			@Payload Map<String, Object> payload) {
	log.info("Received transaction for fraud check:{}",
			payload.get("transactionId"));
	
	try {
		fraudDetectionService.checkTransaction(payload);//Check transaction payload for, from transactioninitiatedevent.
	}
	catch(Exception e) {
		
	}
	
}
}
