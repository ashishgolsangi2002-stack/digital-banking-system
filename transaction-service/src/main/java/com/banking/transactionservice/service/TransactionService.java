package com.banking.transactionservice.service;

import org.springframework.stereotype.Service;

import com.banking.transactionservice.client.AccountServiceClient;
import com.banking.transactionservice.dto.TransactionResponse;
import com.banking.transactionservice.dto.TransferRequest;
import com.banking.transactionservice.repository.TransactionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class TransactionService {

	private final TransactionRepository transactionRepository;
	private final AccountServiceClient accountServiceClient;
	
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
	}
	
}
