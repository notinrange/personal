# ATMMachine | Card se cash tak

**Card pe ID, account mein paisa. State bataye, agla kadam kaisa.**

## Interview mein shuru kaise karun?

**Bas 4 sawaal yaad rakho** — Kya banana hai? Kaise chalega? Kya galat ho sakta hai? Kitna load sambhaalna hai?

“Ek ATM pe ek time mein ek customer maan loon? Pehle successful withdrawal walk through karunga, phir wrong PIN aur cash failure ke cases lunga.”

### Pehle interviewer se kya poochun?

Pehle do sawaal se shuru karo. Baaki details flow ke saath confirm karo.

| Sawaal | Is project mein kya maana hai? |
| --- | --- |
| Bank se live baat karni hai ya local demo hai? | ATM ke map mein accounts hain. Card ki account ID se lookup hota hai. |
| Kaunse transactions support karne hain? | Withdrawal, deposit aur balance check. |
| Galat PIN par kitne retries? | Abhi retry kar sakte ho. Attempt limit ya lockout nahi hai. |
| ₹500 aur ₹100 ke notes ka count bhi track karna hai? | Dispenser sirf total cash rakhta hai. |
| Transaction ke baad card automatically niklega? | Session authenticated rehta hai. Customer eject kar sakta hai. |
| Deposit se dispenser ka cash bhi badhega? | Demo mein sirf account credit hota hai. |

### Functional requirements (FR) — user kya kar sakta hai?

1. Card aur PIN verify karke hi transaction select karne do. Wrong PIN pe retry do.
2. Withdrawal mein positive amount, ATM cash aur account balance check karo. Debit successful ho toh cash do.
3. Deposit pe account credit karo. Debit aur credit ki history rakho. Balance check pe sirf balance dikhao.
4. Card eject karne pe card, account aur selected transaction clear karke IdleState mein laut aao.

### Interview mein flow kaise bataun?

Card → PIN → WITHDRAWAL → ₹5,000 → ATM cash check → account debit → cash dispense → dobara transaction ya eject.

**Galat PIN?** CardInsertedState mein raho. **Balance kam?** Cash nahi niklega. AuthenticatedState mein doosra option chun sakte ho.

**Interviewer pooche “Debit ho gaya, cash nahi nikla toh?”** Demo mein automatic recovery nahi hai. Confirmed failure pe debit reverse karo. Agar outcome unclear hai toh transaction pending rakho aur dispenser record se verify karo. Blind retry se double payout ho sakta hai.

### Non-functional requirements (NFR) — system kitna bharosemand aur fast ho?

Ye design goals interviewer se confirm karo. Demo inki guarantee nahi deta.

| Quality | Kya poochna ya check karna hai? | Design pe kya asar padega? |
| --- | --- | --- |
| Security | PIN aur card details kaise protect karenge? | Demo mein PIN seedha compare hota hai aur full card number print hota hai. Production mein secure PIN verification aur masked logs chahiye. |
| Consistency | Do ATMs se same balance withdraw ho toh overdraft na ho. | Shared bank service mein balance check aur debit ek atomic operation hone chahiye. |
| Recovery | Timeout ya restart ke baad ek withdrawal ka debit do baar na ho. | Har operation ki unique ID aur durable status chahiye. Abhi history memory mein hai. |

**Ab UML pe aao.** “Same button, alag stage pe alag response.” Isliye pehle session ka flow draw karunga, phir `ATMState` aur uski implementations.

## 1. Kaun kisko jaanta hai?

```mermaid
classDiagram
    direction TB
    ATM o-- "0..*" Account : accounts
    ATM --> "0..1" Account : currentAccount
    ATM --> "0..1" Card : currentCard
    ATM *-- "1" CashDispenser : cashDispenser
    Account *-- "0..*" Transaction : history
    class Card {
        -String accountId
        +getAccountId() String
    }
    class ATM {
        +addAccount(account)
        +getAccount(accountId) Account
    }
    class Account {
        -double balance
        +debit(amount) boolean
        +credit(amount)
    }
    class CashDispenser {
        -double totalCash
        +hasSufficientCash(amount) boolean
        +dispenseCash(amount)
    }
```

**ATM pe teen sawaal yaad rakho**

- **Kiska account?** Card pe sirf account ki ID hai. `CardInsertedState` us ID se ATM ke map mein account dhoondhta hai.
- **Abhi kaun use kar raha hai?** `accounts` mein sab registered accounts hain. PIN sahi aur account mil gaya toh wahi account `currentAccount` ban jaata hai. Card nikaalne pe session clear hota hai, map ki entry rehti hai.
- **Paisa kahaan hai?** `Account.balance` bataata hai tumhare paas kitna hai. `CashDispenser.totalCash` bataata hai machine mein kitna hai. Withdrawal ke liye dono mein kaafi paisa chahiye.

### UML symbols kaise yaad rakhein?

| Symbol | Relationship | Hinglish shortcut | Example |
| --- | --- | --- | --- |
| `───>` | Association | Main tumhe jaanta hoon | ATM → currentCard |
| `◇───` | Aggregation | Tum mere paas ho, alag bhi reh sakte ho | ATM ◇── Account |
| `◆───` | Composition | Tum mera hissa ho, tumhari zimmedaari meri | ATM ◆── CashDispenser |
| `- - >` | Dependency | Kaam ke waqt tumhari zaroorat padti hai | CardInsertedState uses ATM |
| `- - ▷` | Realization | Main tumhara contract follow karta hoon | IdleState implements ATMState |
| `───▷` | Inheritance | Main tumhara ek type hoon | Car extends Vehicle (ParkingLotV2 se) |

**Diamond kis taraf?** Puri cheez ki taraf. `Account ◆── 0..* Transaction` mein account apni history ke records khud banaata hai. `0..*` matlab zero ya kai, `0..1` matlab zero ya ek, aur `1` matlab exactly ek.

**Khaali ya bhara diamond?** Demo mein dono ka farak dekho.

```java
// ATMMachine.main mein account pehle se bana hua hai
atm.addAccount(acc1);

// ATM ke constructor mein machine apna dispenser khud banati hai
this.cashDispenser = new CashDispenser(initialCash);
```

**Quick recall** — Reference rakha? Knows-A · Alag se mila aur group ka hissa bana? Aggregation · Apna part, apni ownership? Composition · Sirf method mein use kiya? Uses-A

## 2. Agla kaam kaun decide karta hai?

```mermaid
classDiagram
    direction TB
    ATM --> "1" ATMState : currentState
    class ATMState {
        <<interface>>
        +insertCard(atm, card)
        +enterPin(atm, pin)
        +selectTransaction(atm, type)
        +dispatchCash(atm, amount)
        +ejectCard(atm)
    }
    ATMState <|.. IdleState
    ATMState <|.. CardInsertedState
    ATMState <|.. AuthenticatedState
    ATMState <|.. TransactionSelectedState
    ATMState <|.. DispensingState
    CardInsertedState ..> ATM : setState
```

**State pattern ka shortcut — button wahi, jawaab state ke hisaab se.** ATM paanch state objects banaata hai. Ek waqt pe sirf ek `currentState` hoti hai.

```java
public void enterPin(int pin) { currentState.enterPin(this, pin); }
```

Card daalne se pehle PIN daalo toh `IdleState` bolegi “Pehle card daalo.” Card daalne ke baad wahi call `CardInsertedState` PIN verify karne ke liye use karti hai. Yahan `this` ATM hai, jise state method ke andar use karti hai.

| State | Kya kar sakte ho? |
| --- | --- |
| IdleState | Card daalo. |
| CardInsertedState | PIN daalo. Galat hua toh isi state mein dobara try karo. |
| AuthenticatedState | Withdrawal, deposit ya balance check chuno. |
| TransactionSelectedState | `dispatchCash(amount)` se chuna hua kaam karao. Balance check ke liye demo mein `dispatchCash(0)` hai. |
| DispensingState | Cash nikalne tak ruko. Phir ATM wapas AuthenticatedState mein aata hai. |

## 3. ₹5,000 ki withdrawal ki kahaani

```mermaid
sequenceDiagram
    participant M as ATMMachine
    participant A as ATM
    participant S as TransactionSelectedState
    participant D as CashDispenser
    participant B as Account
    M->>A: insertCard(card1)
    M->>A: enterPin(1234)
    M->>A: selectTransaction(WITHDRAWAL)
    M->>A: dispatchCash(5000)
    A->>S: dispatchCash(this, 5000)
    S->>D: hasSufficientCash(5000)
    D-->>S: true
    S->>B: debit(5000)
    B->>B: Withdrawal record banao
    B-->>S: true, balance ab 10000
    S->>A: setState(dispensingState)
    S->>D: dispenseCash(5000)
    Note over D: Machine mein ab 45000
    S->>A: Selection hatao aur AuthenticatedState mein laut jao
    M->>A: ejectCard()
    Note over A: Session clear, wapas IdleState
```

**Khud se test karo.** Machine mein ₹45,000 hain aur Priya ke account mein ₹8,000. Agar Priya ₹20,000 maange toh kaun rokega? Dispenser ka check pass hoga, lekin `Account.debit()` false dega. Na cash niklega, na withdrawal record banega.
