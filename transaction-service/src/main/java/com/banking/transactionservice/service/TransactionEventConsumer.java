package com.banking.transactionservice.service;

import java.util.Map;

import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import com.banking.transactionservice.entity.Transaction;
import com.banking.transactionservice.entity.TransactionStatus;
import com.banking.transactionservice.repository.TransactionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class TransactionEventConsumer {

	private final TransactionRepository transactionRepository;
	private final RedisTemplate<String, String> redisTemplate;
	private static final long OTP_EXPIRY_MINUTES=5;
	
	/*
	 * Consume verification.required
	 * GenerateOTP and ask users to verify
	 * @Param payload
	 */
	
	public void consumerVerificationRequired(
		@Payload Map<String, Object> payload) {
		
		try {
			String transactionId=(String) payload.get("TransactionId");
			String accountNumber=(String) payload.get("accountNumber");
			String reason=(String) payload.get("reason");
			
			log.info("Verification required - transaction:{} reason:{}",
					transactionId, reason);
			
			Transaction transaction= transactionRepository.findById(transactionId)
					.orElseThrow(()-> new RuntimeException(
							"Transaction not found" + transactionId
							));
			
			//Item Potency guard in order to protect two time credit to receiver and guard. 
			//Verifying user only if status is in processing.
			//If not processing either transaction is completed or flagged.
			
			if(transaction.getStatus()!= TransactionStatus.PROCESSING) {
			log.warn("Transaction {} not PROCESSING - skipping", transactionId);
			return;
		}
			
			//Generate 6 digit OTP
			String otp= String.format("%06d",(int)(Math.random()*900000) + 100000);
			
			//Store OTP in Redis- expires in 5 minutes
			String otpKey= "Verification:otp" + transactionId;
			redisTemplate.opsForValue().set(otpKey, otp, OTP_EXPIRY_MINUTES, TimeUnit.MINUTES);
			
			//Update Status
			transaction.setStatus(TransactionStatus.PENDING_VERIFICATION);
			transactionRepository.save(transaction);
			
			log.info("OTP generated for transaction:{} expires in {} min",
					transactionId, OTP_EXPIRY_MINUTES);
	}
	 
		catch(Exception e) {
			
		}
}
}
