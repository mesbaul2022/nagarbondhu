## Summary
<!-- Briefly describe what this PR implements or fixes -->

## Type of Change
- [ ] `feat` (new feature)
- [ ] `fix` (bug fix)
- [ ] `test` (unit or integration tests)
- [ ] `ci` / `build` (GitHub Actions or Maven/Docker config)
- [ ] `docs` / `refactor` / `chore`

## Verification Checklist
- [ ] Commit messages follow Conventional Commits (`<type>(<scope>): <description>`)
- [ ] `./mvnw.cmd clean test` (or `test-compile`) verified locally with zero errors
- [ ] Both GitHub Actions jobs (`Unit Tests` & `Integration Tests`) checked
- [ ] No hardcoded secrets, `.env`, `.antigravity/`, or `uploads/` committed
- [ ] Exact DB role names (`ADMIN`, `SELLER`, `BUYER`) preserved
