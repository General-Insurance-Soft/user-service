package app.g_agent.user_service.service;

public class SmsProviderException extends RuntimeException {

	private final boolean notSubmitted;

	public SmsProviderException(String message) {
		this(message, false);
	}

	public SmsProviderException(String message, boolean notSubmitted) {
		super(message);
		this.notSubmitted = notSubmitted;
	}

	public SmsProviderException(String message, Throwable cause) {
		super(message, cause);
		this.notSubmitted = false;
	}

	public boolean isNotSubmitted() { return notSubmitted; }
}
