package com.banking.transactionservice.service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.kafka.common.Uuid;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.banking.transactionservice.client.AccountServiceClient;
import com.banking.transactionservice.dto.TransactionResponse;
import com.banking.transactionservice.dto.TransferRequest;
import com.banking.transactionservice.entity.Transaction;
import com.banking.transactionservice.entity.TransactionStatus;
import com.banking.transactionservice.entity.TransactionType;
import com.banking.transactionservice.event.TransactionInititatedEvent;
import com.banking.transactionservice.repository.TransactionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class TransactionService {

	private final TransactionRepository transactionRepository;
	private final AccountServiceClient accountServiceClient;
	
	private final KafkaTemplate<String, Object> kafkaTemplate;
	private final RedisTemplate<String, String> redisTemplate;
	
	private static final String TRANSACTION_INITIATED_TOPIC="transaction.initiated";
	private static final String TRANSACTION_COMPLETED_TOPIC="transaction.completed";
	private static final String TRANSACTION_REFUNDED_TOPIC="transaction.refunded";
	
	/*
	 * SAGA STEP 1: Initiate Transfer
	 * Deducts from Sender via feign
	 * Saves transaction ad PROCESSING
	 * returns
	 * @param request
	 * @return
	 */
	public TransactionResponse transfer(TransferRequest request) {
		log.info("SAGA START- Transfer: {} -> {} amount: {}",
				request.getSenderAccountNumber(),
				request.getReceiverAccountNumber(),
				request.getAmount());
		
		//SAGA STEP 1:DEDUCT from sender
		accountServiceClient.deductBalance(
				request.getSenderAccountNumber(),
				request.getAmount()
				);
		
		Transaction transaction= new Transaction();
		transaction.setSenderAccountNumber(request.getSenderAccountNumber());
		transaction.setReceiverAccountNumber(request.getReceiverAccountNumber());
		transaction.setAmount(request.getAmount());
		transaction.setType(TransactionType.TRANSFER);
		transaction.setStatus(TransactionStatus.PROCESSING);
		transaction.setDescription(request.getDescription());
		transaction.setReferenceNumber(UUID.randomUUID().toString());
		
		Transaction savedTransaction=transactionRepository.save(transaction);
		log.info("Transaction saved as PROCESSING: {}", savedTransaction.getId());
		
		//SAGA STEP-2: publish for fraud check
		TransactionInititatedEvent event= new TransactionInititatedEvent(
	 		savedTransaction.getId(),
			savedTransaction.getSenderAccountNumber(),
			savedTransaction.getRecieverAccountNumber(),
			savedTransaction.getAmount(),
			savedTransaction.getDescription()
				);
		
		kafkaTemplate.send(TRANSACTION_INITIATED_TOPIC, event);
		log.info("SAGA STEP 2- TransactionInitiatedEvent published:{}, savedTransaction.getId()");
		
		return mapToResponse(savedTransaction);
	}
	
	public TransactionResponse getTransaction(String transactionId ) {
		return mapToResponse(transactionRepository
				.findById(transactionId)
				.orElseThrow()
				.orElseThrow(() -> new RuntimeException(
						"Transaction not found:" +transactionId
				)));
				
	}
	
	//History of transaction for a particular account number
	public List<TransactionResponse> getTransactionHistory(String accountNumber){
		
		return transactionRepository.findBySenderAccountNumberOrderByCreatedAtDesc( accountNumber)
				.stream()
				.map(this::mapToResponse)
				.collect(Collectors.toList());
	}
	
	public TransactionResponse verifyOTP(String transactionID, String otp) {
		log.info("OTP verification for the transaction:{}", transactionID);
		
		Transaction transaction = transactionRepository.findById(transactionID)
				.orElseThrow(() -> new RuntimeException(
						"Transaction not found:" + transactionID
				));
		
		String otpKey= "Verification:otp"+ transactionID;
		String storedOtp= redisTemplate.opsForValue().get(otpKey);
		
		if(storedOtp==null) {
			//OTP expired
			log.warn("OTP expired for transaction:{}", transactionID);
			compensateTransaction(transaction , "OTP expired- transaction cancelled and amount refunded");
			return mapToResponse(transaction);	
		}
		
		if(!storedOtp.equals(otp)) {
			log.warn("Wrong OTP- blocking account and refunding:{}", transactionID);
			redisTemplate.delete(otpKey);
			blockAccountAndCompensate(transaction, "Wrong OTP entered- transaction cancelled" +
			"account blocked for security");
			
			return mapToResponse(transaction);;
		}
		
		//OTP correct- complete transaction
		log.info("OTP verified- completing transaction:{}", transactionID);
		redisTemplate.delete(otpKey);
		completeTransaction(transaction);
		return mapToResponse(transaction);
		
	}
	
	private void compensateTransaction(Transaction transaction, String reason) {
		log.warn("SAGA COMPENSATION - refunding")
	}
	
	
	private TransactionResponse mapToResponse(Transaction transaction) {
		TransactionResponse response= new TransactionResponse();
		response.setId(transaction.getId());
		response.setSenderAccountNumber(transaction.getSenderAccountNumber());
		response.setReceiverAccountNumber(transaction.getReceiverAccountNumber());
		response.setAmount(transaction.getAmount());
		response.setType(transaction.getType());
		response.setStatus(transaction.getStatus());
		response.setDescription(transaction.getDescription());
		response.setReferenceNumber(transaction.getReferenceNumber());
		response.setFailureReason(transaction.getFailureReason());
		response.setCreatedAt(transaction.getCreatedAt());
		response.setCompletedAt(transaction.getCompletedAt());
		
		return response;
	}
	//User inititated a transaction and user published an event
}
