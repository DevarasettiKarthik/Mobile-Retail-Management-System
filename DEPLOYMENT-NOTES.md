# Deployment and changes
Default customer catalogue now uses MySQL. Only active non-demo products are public.
The schema is structure-only; import verified inventory separately or add it through Admin.
CSS changes stabilize scrollbar space, hover movement and navigation link sizing.
Public links are prefetched on hover/focus; this is still a multi-page application, not an SPA.
Keep Spring Boot static resources and API on the same origin. Deploy a separate managed MySQL database.
Set SPRING_PROFILES_ACTIVE=live, DB_URL, DB_USERNAME, DB_PASSWORD, ADMIN_PASSWORD, PUBLIC_ORIGIN and other required secrets using host environment variables.
Use HTTPS. Check the existing README-PRELAUNCH.md and .env.example for configuration.
Build with mvnw.cmd clean package on Windows or sh mvnw clean package on Linux. Run the generated JAR.
Import database/sailaja_mobiles.sql into an empty MySQL 8 database; on managed MySQL remove CREATE DATABASE/USE statements if the provider assigns a database.
Do not overwrite an existing database with this dump. Keep the original archive for migrations and Git history.
Runtime/browser/database tests have not been performed.
