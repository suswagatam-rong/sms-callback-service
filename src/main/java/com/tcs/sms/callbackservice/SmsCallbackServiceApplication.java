package com.tcs.sms.callbackservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
public class SmsCallbackServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(SmsCallbackServiceApplication.class, args);
	}

}
