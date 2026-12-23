# User service

## CRM SMS integration

The CRM SMS API is served by user-service at `/api/v1/sms`. It stores tenant-scoped templates and campaigns, sends immediate campaigns through Celcom Africa, and dispatches due scheduled campaigns in the background. Scheduled sends follow the organization's SMS enabled state, configured time zone, send window, blocked weekdays, and campaign retention setting. Calendar-linked schedules use the selected event's time and recurrence.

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
