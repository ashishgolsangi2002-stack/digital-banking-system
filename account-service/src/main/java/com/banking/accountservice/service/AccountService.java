package com.banking.accountservice.service;

import org.springframework.stereotype.Service;

import com.banking.accountservice.dto.AccountResponse;
import com.banking.accountservice.dto.CreateAccountRequest;
import com.banking.accountservice.entity.Account;
import com.banking.accountservice.repository.AccountRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * All money movement methods will be Account Service
 */

@Service
@Slf4j
public class AccountService {

	private final AccountRepository accountRepository;
	
	public AccountResponse createAccount(CreateAccountRequest request) {
		log.info("Creating account for:{}",request.getEmail());
	}
	
	if(accountRepository.existsByEmail(request.getEmail())) {
		throw new RuntimeException("Account already exists for email");
	}
	
	Account account= new Account();
account.setAccountHolderName(request.getAccountHolderName());
account.setEmail(request.getEmail());
account.setPhone(request.getPhone());
account.setAccountType(request.getAccountType());
account.setStatus(AccountStatus.ACTIVE);
account.setbalance(request.getInitialDeposit());
account.setAccountNumber(generateAccountNumber());//Must be 12 digit and unique
account.setDailyTransactionLimit(request.getDailyTransactionLimit());;


}