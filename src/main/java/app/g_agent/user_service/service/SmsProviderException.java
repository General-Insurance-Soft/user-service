package app.g_agent.user_service.service;

public class SmsProviderException extends RuntimeException {

	public SmsProviderException(String message) {
		super(message);
	}

	public SmsProviderException(String message, Throwable cause) {
		super(message, cause);
	}
}
