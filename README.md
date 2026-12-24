# User service

## CRM SMS integration

The CRM SMS API is served by user-service at `/api/v1/sms`. It stores tenant-scoped templates and campaigns, sends immediate campaigns through Celcom Africa, and dispatches due scheduled campaigns in the background. Scheduled sends follow the organization's SMS enabled state, configured time zone, send window, blocked weekdays, and campaign retention setting. Calendar-linked schedules use the selected event's time and recurrence.

The SMS page also offers **Run SMS scheduler**. It checks today's enabled birthday and policy-expiry reminders and the organization's due scheduled campaigns. Messages outside the sending window remain queued. Sent or queued events and attempts with uncertain outcomes are not resent; explicit provider rejections and requests known not to have been submitted can be retried. Review campaigns left in `SENDING` and reconcile uncertain failures with the provider before taking further action. Event deduplication depends on retained campaign history; older reminders without event identifiers are matched conservatively by recipient and policy number.

Automated reminders are queued and processed by the scheduled campaign poller (normally within 60 seconds). Scheduled campaigns are marked `SENDING` in a committed transaction before contacting the provider. An interruption can therefore leave a campaign requiring manual review rather than risking a duplicate. Provider acceptance does not guarantee handset delivery.

With schema auto-update disabled, add nullable `sms_campaign.last_attempt_scheduled_at` (datetime), `sms_campaign_recipient.reminder_event_key` (varchar(100)), and `sms_campaign_recipient.provider_rejected` (boolean) before deploying. Stop older scheduler instances before starting the updated version.

Configure the provider in the service environment; do not put account values in source control:

| Environment variable | Purpose |
| --- | --- |
| `CELCOM_API_BASE_URL` | API base URL; defaults to `https://isms.celcomafrica.com/api/services` |
| `CELCOM_API_KEY` | Celcom Africa API key |
| `CELCOM_PARTNER_ID` | Celcom Africa partner ID |
| `CELCOM_SHORTCODE` | Approved sender ID |
| `SMS_SCHEDULER_DELAY_MS` | Scheduled campaign polling delay; defaults to 60 seconds |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | Schema mode; defaults to `update` so scheduled campaigns and settings survive service restarts |

Linux set up example

export CELCOM_API_KEY="your-api-key"
export CELCOM_PARTNER_ID="your-partner-id"
export CELCOM_SHORTCODE="123456"

Provider documentation: [Celcom Africa SMS API](https://www.celcomafrica.com/developers).

No live provider request is made by the automated tests.

## Notifications

The notification bell refreshes every five minutes. It reports policies expiring within 14 days; scheduled SMS and default-calendar events (including enabled public holidays) in the next three days; recent SMS failures (last seven days); campaigns stuck in Sending for more than five minutes; and low SMS credits when the low-credit alert setting is enabled. SMS balance lookup and policy service failures appear as warnings rather than an empty success state. SMS issue notifications and policy expiry summaries reappear each day while applicable; each scheduled campaign occurrence or calendar event is shown once.

Read status belongs to each user and organization and is stored in the `notification_read` table. Opening a notification marks it read; mark-all applies to the notifications currently loaded. With schema auto-update disabled, provision this table from the `NotificationRead` entity, including its unique organization/user/key constraint. Deploy the updated policy-service alongside user-service.
