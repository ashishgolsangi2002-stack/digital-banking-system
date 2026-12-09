package com.banking.accountservice.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;

import com.banking.accountservice.dto.AccountResponse;
import com.banking.accountservice.dto.CreateAccountRequest;
import com.banking.accountservice.entity.Account;
import com.banking.accountservice.entity.AccountStatus;
import com.banking.accountservice.repository.AccountRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * All money movement methods will be Account Service
 */

@Service
@Slf4j
public class AccountService {

	private final AccountRepository accountRepository;
	private static SecureRandom secureRandom=new SecureRandom();
	
	public AccountResponse createAccount(CreateAccountRequest request) {
		log.info("Creating account for:{}",request.getEmail());
	
	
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
account.setDailyTransactionLimit(
request.getAccountType()==AccountType.SAVINGS
? new BigDecimal("100000")
:new  BigDecimal("500000")
);

Account savedAccount=accountRepository.save(account);
log.info("Account created:{}",savedAccount.getAccountNumber());

return mapToResponse(savedAccount);
}




public AccountResponse getAccount(String accountNumber) {
	Account account= accountRepository.findByAccountNumber(accountNumber)
			.orElseThrow(()->new RuntimeException("Account not found"));
	return mapToResponse(account);
}

public BigDecimal getBalance(String accountNumber) {
	Account account= accountRepository.findByAccountNumber(accountNumber)
			.orElseThrow(()->new RuntimeException("Account not found"));
	account.setStatus(AccountStatus.BLOCKED);
	accountRepository.save(account);
	log.info("Account Blocked:{}", accountNumber);
	return account.getBalance();
}

/**
 * Get account by accountNumber- called by fraud detection service by kafka
 * Block account- called by fraud detection service by kafka
 * @param accountNumber
 */
public void blockAccount(String accountNumber) {
	log.info("Blocking account:{}", accountNumber);
	Account account= accountRepository.findByAccountNumber(accountNumber)
			.orElseThrow(()->new RuntimeException("Account not found"));
	account.setStatus(AccountStatus.BLOCKED);;
 accountRepository.save(account);
 log.info("Account Blocked:{}", accountNumber);
}

/**
 * @Deduct balance from sender account
 * Called by Transaction Service
 * @Param accountNumber
 * @param amount
 * @return
 */

public void deductBalance(String accountNumber, BigDecimal amount) {
	log.info("Deducting balance {} from account:{}",amount, accountNumber);
	
	Account account= accountRepository.findByAccountNumber(accountNumber)
			.orElseThrow(()->new RuntimeException("Account not found"));
	
	if(account.getStatus()!=AccountStatus.ACTIVE) {
		throw new RuntimeException("Account is not active");
	}
	
	if(account.getBalance().compareTo(amount)<=0) {
		throw new RuntimeException("Insufficient funds for account" + accountNumber);
			}
	
	account.setBalance(account.getBalance().substract(amount));
	accountRepository.save(account);
	
	log.info("Balance deducted {} from account:{}", account.getBalance());
}

/**
 * Credit Balance
 * Called by transcation service via kafka
 * @param accountNumber
 * @param amount
 */
public void creditBalance(String accountNumber, BigDecimal amount) {
	log.info("crediting {} to account:{}", amount, accountNumber);
	Account account= accountRepository.findByAccountNumber(accountNumber)
			.orElseThrow(()->new RuntimeException("Account not found"));
	account.setBalance(account.getBalance().add(amount);
accountRepository.save(account);)
	log.info("Balance Credited New Balance: {}",account.getBalance());
	
	
	
//Generate unique 12 digit account number
private String generateAccountNumber() {
	
	String accountNumber;
	
	do {
		
		long number=secureRandom.nextLong(1_000_000_000_000L);//generates random number from 0 to 999999999999
		
		accountNumber + String.format("%012d", number);//format to 12 digit with leading zeros
		
		
		
	} while(accountRepository.existsByAccountNumber(accountNumber));
	//Is there any user with he same account number generated?
	return accountNumber;	
	
	
}

private AccountResponse mapToResponse(Account account) {
	AccountResponse response=new AccountResponse();
 response.setId(account.getId());
 response.setAccountNumber(account.getAccountNumber());
 response.setAccountHolderName(account.getAccountHolderName());
 response.setEmail(account.getEmail());
 response.setPhone(account.getPhone());
 response.setAccountType(account.getAccountType());
 response.setStatus(account.getStatus());
 response.setBalance(account.getBalance());
 response.setDailyTransactionLimit(account.getDailyTransactionLimit());
 response.setCreatedAt(account.getCreatedAt());
 