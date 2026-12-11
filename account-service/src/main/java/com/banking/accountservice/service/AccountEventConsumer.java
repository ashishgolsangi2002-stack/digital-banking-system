package com.banking.accountservice.service;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
Consume the events.
Transaction  Service publish event transaction.initiated and that event consumed by AccountEventConsumer
it hits a method deduct balance 
*/
//Block account or credit

@Service
@Slf4j
@RequiredArgsConstructor
public class AccountEventConsumer {
	private final AccountService accountService;
	/**
	 * Consume transaction.completed events from kafka
	 * Credits receiver account
	 * @param payload
	 */

	@KafkaListener(topics="transaction.completed",)
 public void consumeTransactionCompleted( //No fraud Detected
	 @Payload Map<String, Object> payload){
		 
		 try {
			
			 String receiverAccount= (String)payload.get("receiverAccountNumber");
			 BigDecimal amount=new BigDecimal(payload.get("amount").toString());
			 log.info("Crediting account:{} amount:{}",receiverAccount, amount);
		 }
		 catch(Exception e) {
			 log.error("Errror crediting account {}", e.getMessage());;
		 }
	 }
	
	//We are going to consume two different events from different Services, we will keep single group for both of them.
	
	/**
	 * Consume transaction.fraud-detected events from kafka
	 * Block flagged account
	 * @param payload
	 */
	
	@KafkaListener(topics="fraud.detected")
	public void consumeFraudDetected(@Payload Map<String, Object> payload) {
		 
	 } try { 
		
		 String accountnumber=(String) payload.get("accountNumber");
		 log.info("Fraud detected-blocking account:{}", accountNumber);
		 
		 accountService.blockAccount(accountNumber);
		 
	 }
	 catch(Exception e){
		 log.error("Error blocking account:{}", e.getMessage());
	 }
	
 }


