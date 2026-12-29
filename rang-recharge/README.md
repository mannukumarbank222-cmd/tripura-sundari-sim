# Rang Recharge (demo)

Android demo of a recharge + bill payment app (package `com.playrang.recharge`, v1.0).
Pure Java, UI built in code, no libraries, **no permissions**, minSdk 21 / targetSdk 34. English + Hindi.

**DEMO MODE:** no money is collected. The pay step shows a simulated UPI app chooser; the wallet is pretend money.

## Plugging in real services later
- `core/RechargeProvider` – operators, plans, bills and fulfilment. Demo: `demo/DemoRechargeProvider`.
- `core/PaymentGateway` – collects money. Demo: `demo/DemoPaymentGateway` (never builds a UPI intent).
- Swap both in `core/Services`. Real calls must go through your own server (keys never in the app), and a payment
  must be verified server-side before the recharge is fulfilled. The UPI PIN is always typed in the user's UPI app.

## Security
App PIN, password and security answer: salted PBKDF2 (HmacSHA1, 12000 iterations) in app-private prefs, backup disabled.
5 wrong tries → 30 s wait. Demo OTP for "forgot PIN" is shown on screen (a live app would send it by SMS).

## Build
`gradle assembleRelease` in this folder (CI: `.github/workflows/rang-recharge.yml`), then sign with your own key.
