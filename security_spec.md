# OmniCalc Pro Security Specification

## 1. Data Invariants
- Every `UserProfile` at `/users/{userId}` belongs exclusively to `request.auth.uid == userId` and `data.userId == request.auth.uid`.
- Every `CalculationRecord` at `/users/{userId}/calculations/{calcId}` belongs exclusively to `request.auth.uid == userId` and `data.userId == request.auth.uid`.
- Unauthenticated callers cannot read, list, create, update, or delete any document.
- Cross-user reads, lists, creates, updates, and deletes are strictly denied.
- Immutable fields (`userId`, `createdAt`) cannot be modified during `update`.
- Every string field enforces strict `.size()` bounds and enum allowlists where applicable.

## 2. The "Dirty Dozen" Payloads
1. **Unauthenticated Profile Read**: `GET /users/alice_123` with `auth == null` -> REJECT.
2. **Cross-User Profile Read**: `GET /users/bob_456` as `alice_123` -> REJECT.
3. **Spoofed UserId on Profile Create**: `CREATE /users/alice_123` with `userId: "bob_456"` -> REJECT.
4. **Ghost Field Injection (Shadow Update)**: `UPDATE /users/alice_123` adding `isAdmin: true` -> REJECT via `hasOnly`.
5. **Immutable `createdAt` Tampering**: `UPDATE /users/alice_123` mutating `createdAt` -> REJECT.
6. **Invalid Subscription Tier Enum**: `CREATE /users/alice_123` with `subscriptionTier: "hacked_tier"` -> REJECT.
7. **Negative Counter Poisoning**: `UPDATE /users/alice_123` with `totalCalculations: -5` -> REJECT.
8. **Oversized Expression DoS**: `CREATE /users/alice_123/calculations/calc_1` with 2000-char `expression` -> REJECT.
9. **Invalid Calculation Category**: `CREATE /users/alice_123/calculations/calc_1` with `category: "unknown"` -> REJECT.
10. **Cross-User Calculation Creation**: `CREATE /users/bob_456/calculations/calc_1` as `alice_123` -> REJECT.
11. **Unfiltered List Scraping**: `LIST /users/alice_123/calculations` without matching `userId` ownership -> REJECT.
12. **Future Timestamp Injection**: `CREATE /users/alice_123/calculations/calc_1` with `createdAt > request.time` -> REJECT.
