package com.banking.frauddetectionservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.banking.frauddetectionservice.client.AccountServiceClient;
import com.banking.frauddetectionservice.model.FraudCheckResult;

import lombok.RequiredArgsConstructor;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class FraudDetectionService {
	
	private final AccountServiceClient accountServiceClient;
	private final KafkaTemplate<String,Object> kafkaTemplate;
	private final RedisTemplate<String, String> redisTemplate;
	
	@Value("${fraud.max-transactions-per-minute}")
	private int maxTransactionsPerMinute;
	
	@Value("${fraud.suspicious-amount-multiplier}")
	private double suspiciousAmountMultiplier;
	
	@Value("${fraud.max-balance-percentage}")
	private double maxBalancePercentage;
	
	private static final String VERIFICATION_REQUIRED_TOPIC="verification.required";
	private static final String FRAUD_CHECK_CLEAN_RESULT_TOPIC="verification.required.clean";

	public void checkTransaction(Map<String, Object> payload) {
		String transactionId=(String)payload.get("transactionId");
		String accountNumber=(String)payload.get("senderAccountNumber");
		BigDecimal amount= new BigDecimal(payload.get("amount").toString());
			
		BigDecimal senderBalance=accountServiceClient.getBalance(accountNumber);
		
		log.info("Checking transaction:{} account:{} amount:{} balance:{}"
				,transactionId, accountNumber, amount, senderBalance);
		
		FraudCheckResult result=performFraudCheck(accountNumber, amount, senderBalance);
		
		if(result.isFraud()) {
		//we are going to publish verification.required event.	
		log.info("Suspicious activity detected-account:{}"+ 
		"reason:{}- requesting OTP verififcation", 
		accountNumber, result.getReason());
		
		/* Transaction Service consume this event and generate OTP.
		Publish event OTP.generated
		OTP.generated will be consumed by notification service.
		*/
		Map<String,Object> verificationEvent= new HashMap<>();
		verificationEvent.put("transactionId", transactionId);
		verificationEvent.put("accountNumber", accountNumber);
		verificationEvent.put("amount", amount);
		verificationEvent.put("reason", result.getReason());
		
		kafkaTemplate.send(VERIFICATION_REQUIRED_TOPIC, transactionId,verificationEvent);
		
		
	}
		
		else {
			//Transaction is clean
			log.info("Transaction clean");
			
			Map<String, Object> transactionCleanEvent= new HashMap<>();
			transactionCleanEvent.put("transactionId", transactionId);
			transactionCleanEvent.put("isFraud", false);
			
			
			kakfaTemplate.send(FRAUD_CHECK_CLEAN_RESULT_TOPIC, transactionID, transactionCleanEvent);
			
		}
}
	//Implement perform fraud check
	private FraudCheckResult performFraudCheck( //perform 3 pattern 1)Velocity check 2)Average transaction of user 3)Balance check
			String accountNumber,
			BigDecimal amount,
			BigDecimal senderBalance) {
		
		//Pattern 1: Velocity Check
		if(isVelocityExceeded(accountNumber)) {
			return new FraudCheckResult(
				true,	"Too Many Tranascation in 60 seconds" +
			"-Velocity limit exceeded");
		}
		
		//Pattern 2: Amount check
		if(isAmountSuspicious(accountNumber, amount)) {
			return new FraudCheckResult(
					true,	"Unusual transaction amount" +
				"-exceeds 3X your average transaction amount");
			
		}
		
		//pattern 3: Balance Check
		if(senderBalance.compareTo(BigDecimal.ZERO)>0
			&& isBalanceCheckFailed(senderBalance, amount)){
		return new	FraudCheckResult(true, "Transaction exceeds 90% of account balance");
			}
		
	return new FraudCheckResult(false, null);
			
	}
	
	private boolean isVelocityExceeded(String accountNumber) {
		  String key= "fraud:velocity" + accountNumber;
		  Long count=redisTemplate.opsForValue().increment(key);
		  
		  if(count != null && count==1) {
			  redisTemplate.expire(key, TimeUnit.SECONDS);
		  }
		  
		  log.info("Velocity check -amount:{} count:{}/{}",
				  accountNumber, count, maxTransactionsPerMinute);
		  
		  return count!=null && count > maxTransactionsPerMinute;
	}
	
	private boolean isAmountSuspicious(String accountNumber, BigDecimal amount) {
		String avgKey= "fraud:avg_amount" + accountNumber;
		String avgStr= redisTemplate.opsForValue().get(avgKey);
		
		if(avgStr== null) {
		redisTemplate.opsForValue().set(avgKey, amount.toString());
		return false;
	}
		
		BigDecimal avgAmount= new BigDecimal(avgStr);
		BigDecimal threshold= avgAmount.multiply(
				BigDecimal.valueOf(suspiciousAmountMultiplier));
				
		//update running average
		BigDecimal newAvg= avgAmount.add(amount)
				.divide(BigDecimal.valueOf(2),2 , RoundingMode.HALF_UP);
		
		redisTemplate.opsForValue().set(avgKey,  newAvg.toString());
		
		log.info("Amount check - amount:{} threshold:{} suspicious:{}" ,
			amount, threshold, amount.compareTo(threshold)>0);;
			
			return amount.compareTo(threshold)>0;
}
	
	private boolean isBalanceCheckFailed(BigDecimal senderBalance, BigDecimal amount) {
		
		BigDecimal maxAllowed= senderBalance.multiply(
BigDecimal.valueOf(maxBalancePercentage));
		
		log.info("Balance check- amount:{} maxAllowed:{} suspicious:{}",
				amount, maxAllowed, amount.compareTo(maxAllowed)>0);
		
		return amount.compareTo(maxAllowed)>0;
		
	}
}
