# AWS deployment

This deployment uses source-based Elastic Beanstalk environments; Docker is not required on the developer's computer. Use separate environments for the Spring Boot API and FastAPI service, an RDS MySQL database, and an ElastiCache Redis endpoint. Serve the built React app from a private S3 bucket through CloudFront.

## Build source bundles

From the repository root, run:

```bash
bash deploy/aws/package-artifacts.sh
```

The script runs the Maven tests and package, runs `npm ci` and the frontend production build, then creates:

- `deploy/aws/artifacts/spring-boot-backend.zip`
- `deploy/aws/artifacts/fastapi-genai-service.zip`
- `deploy/aws/artifacts/frontend.zip`

The Python source bundle intentionally excludes `.env`, `.venv`, and local test files. Upload the first two bundles as Elastic Beanstalk application versions. Extract `frontend.zip` and sync its contents to the CloudFront S3 origin. No credentials or AWS resources are created by the packaging script.

## AWS resources and networking

1. Create a VPC spanning at least two Availability Zones. Place the public API load balancer in public subnets. Keep RDS, Redis, and the FastAPI environment in private subnets. Give the FastAPI environment outbound HTTPS access to Google's Gemini API through a NAT gateway.
2. Create an RDS for MySQL 8 database named `secure_genai` with automated backups, encryption at rest, and no public access. Apply `mysql/schema.sql` from a migration runner inside the VPC before deploying the backend; JPA is configured to validate the schema, not create or migrate it.
3. Create an encrypted ElastiCache Redis deployment with in-transit encryption and authentication. Allow the Spring Boot environment to connect to Redis and RDS only. Allow the Spring Boot environment to reach the FastAPI internal load balancer; do not expose `/ai/rag` publicly.
4. Create a Java 17 Elastic Beanstalk environment for Spring Boot and a Python Elastic Beanstalk environment for FastAPI. Use the included `Procfile` and `.ebextensions` health-check settings. Configure environment security groups so only the public API load balancer reaches Spring Boot and only Spring Boot reaches FastAPI. Set the API load balancer idle timeout above the backend's 45-second GenAI read timeout.
5. In CloudFront, use the private S3 bucket as the default origin and route `/api/*` to the Spring Boot load balancer. Disable caching for `/api/*`, forward the `Authorization` header and query strings, and allow the API's required HTTP methods. Configure SPA error responses to serve `/index.html` for client-side routes, then attach an HTTPS certificate and domain.

For private RDS schema setup, use a temporary migration runner or an SSM Session Manager tunnel into the VPC. Do not make RDS public to simplify setup.

## Runtime configuration

Set non-secret values as Elastic Beanstalk environment properties. For secret values, use [Elastic Beanstalk's Secrets Manager environment-variable integration](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/AWSHowTo.secrets.env-vars.html) on a platform release from March 26, 2025 or later, and grant the EC2 instance profile `secretsmanager:GetSecretValue` (and `kms:Decrypt` when using a customer-managed KMS key). Example `.ebextensions` setting:

```yaml
option_settings:
  aws:elasticbeanstalk:application:environmentsecrets:
    JWT_SECRET: arn:aws:secretsmanager:<region>:<account-id>:secret:<jwt-secret>
```

Apply the same approach for database credentials, Redis credentials, the internal service key, and the Gemini key. Do not put secret values in this repository or in source bundles. Elastic Beanstalk refreshes environment secrets at instance bootstrap; redeploy or refresh the environment after rotating a secret.

| Environment | Variables |
| --- | --- |
| Spring Boot | `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SPRING_DATA_REDIS_URL`, `JWT_SECRET`, `JWT_EXPIRATION_SECONDS`, `GENAI_SERVICE_URL`, `GENAI_INTERNAL_SECRET` |
| FastAPI | `GENAI_INTERNAL_SECRET`, `GEMINI_API_KEY`, `GEMINI_MODEL` |

The Spring Boot source bundle activates the `aws` profile automatically. Use the same long, random `GENAI_INTERNAL_SECRET` in both services. Generate a unique `JWT_SECRET` of at least 32 bytes. Configure `SPRING_DATA_REDIS_URL` with the `rediss://` scheme and the ElastiCache authentication credentials. Use the private FastAPI load-balancer URL for `GENAI_SERVICE_URL`.

For RDS, set `SPRING_DATASOURCE_URL` to the private endpoint and enable certificate verification, for example:

```text
jdbc:mysql://<rds-endpoint>:3306/secure_genai?sslMode=VERIFY_IDENTITY&serverTimezone=UTC
```

Install the current RDS CA certificate in the Java trust store used by the environment. The `aws` Spring profile has no development-secret or local-database fallbacks and selects Redis-backed rate limiting. The default local profile continues to use local MySQL and in-memory limiting.

The frontend uses relative `/api` requests by default, which works with the CloudFront origin routing above. If the frontend and API use different origins instead, build with `VITE_API_BASE_URL` set to the HTTPS API origin and configure Spring Security CORS for that exact frontend origin.

## Before public launch

- Keep RDS, Redis, and FastAPI private; restrict security groups to the minimum required service-to-service paths.
- Use CloudWatch logs/alarms, RDS backups, Redis monitoring, and an Elastic Beanstalk deployment/rollback process.
- Configure CloudFront security headers and a strict Content Security Policy. The app currently stores access JWTs in `localStorage`; an HttpOnly-cookie session and CSRF protection are recommended before using it with high-risk accounts.
- Email verification and password recovery are not implemented. Add those flows if account recovery is required.
- Test schema restore, secret rotation, Redis outage behavior, and scaling before directing production users to the app.
