# Security (step 3)

| Endpoint | No login | analyst | admin |
|---|---|---|---|
| `GET /actuator/health` | yes | yes | yes |
| `GET /breaks`, `GET /stats` | 401 | yes | yes |
| `POST /breaks/{breakId}/resolve` | 401 | 403 | yes |
| Anything else | 401 | 403 | 403 |

- Login is HTTP Basic. Passwords come from the `ANALYST_PASSWORD` and `ADMIN_PASSWORD`
  environment variables and are BCrypt-hashed in memory.
- The service does not start if either variable is missing.
- Resolving a break removes it from the open list and logs who did it. `/stats` still counts it,
  because it counts every break ever raised.

## Known limits

- HTTP Basic sends the password with every request, so it needs HTTPS outside localhost.
- CSRF protection is off because this is an API with no web pages. Turn it on if a browser UI is added.
- Users are fixed in config. A real deployment would use JWTs from an identity provider.
- Resolutions live in memory and in the log only, so they are lost on restart.
