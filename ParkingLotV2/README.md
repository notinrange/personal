# ParkingLotV2 | Gate se exit tak

**Floor pe spot, spot pe gaadi. Ticket mein dono, payment pe azaadi.**

## Interview mein shuru kaise karun?

**Bas 4 sawaal yaad rakho** — Kya banana hai? Kaise chalega? Kya galat ho sakta hai? Kitna load sambhaalna hai?

“Ek multi-floor parking lot maan loon? Pehle entry se exit tak ek gaadi ka flow samajhte hain. Phir do gates pe ek saath entry ka case lenge.”

### Pehle interviewer se kya poochun?

Pehle do sawaal se shuru karo. Baaki details flow ke saath confirm karo.

| Sawaal | Is project mein kya maana hai? |
| --- | --- |
| Kitne lots aur gates hain? | Ek singleton lot, multiple floors. Gates alag se model nahi kiye. |
| Kaunsi gaadi kis spot mein lag sakti hai? | Bike SMALL, car COMPACT, truck LARGE. Exact match chahiye. |
| Nearest spot chahiye ya pehla khaali? | Floors aur spots jis order mein add hue, usmein pehla matching spot. |
| Exit pe ticket ID deni hai ya plate? | Licence plate se active ticket milta hai. |
| Billing ka rule aur payment options kya hain? | Minimum ek ghanta. Poore minutes ko next hour tak round up karte hain. Cash ya card. |
| Reservation, lost ticket aur payment retry bhi chahiye? | Ye flows demo mein nahi hain. |

### Functional requirements (FR) — user kya kar sakta hai?

1. Entry pe duplicate plate roko. Matching spot mile toh occupy karo aur ticket do.
2. Ticket mein vehicle, spot aur entry time rakho. Plate se ticket dhoondh pao.
3. Exit pe duration aur vehicle type se fee nikalo. Payment ke baad spot free karo aur active ticket hatao.

### Interview mein flow kaise bataun?

Car aayi → plate check → COMPACT spot → ticket → 61 minute baad exit → ₹80 → payment → spot free.

**Spot nahi mila?** Entry reject hogi, ticket nahi banega. **Plate nahi mili?** Exit fee calculate karne se pehle rukega.

**Interviewer pooche “Payment fail ho gaya toh?”** Abhi `pay()` ka return type `void` hai. Failure ka explicit result nahi hai. Design extend karte waqt payment confirm hone tak ticket active aur spot occupied rakho. Retry par ek hi payment do baar charge na ho.

### Non-functional requirements (NFR) — system kitna bharosemand aur fast ho?

Ye design goals interviewer se confirm karo. Demo inki guarantee nahi deta.

| Quality | Kya poochna ya check karna hai? | Design pe kya asar padega? |
| --- | --- | --- |
| Concurrency | Do gates ek hi last spot maangein toh sirf ek ticket bane. | Spot check, booking aur ticket update ek saath protect karne honge. |
| Performance | Peak time pe kitni gaadiyan per minute aur kitna wait acceptable hai? | Abhi linear scan hai. Zaroorat pade toh type ke hisaab se free spots index karo. |
| Recovery | Restart ke baad bhi active ticket aur occupied spot match karein. | Abhi data memory mein hai. Dono updates ek database transaction mein save kar sakte hain. |

**Ab UML pe aao.** “Kaun aaya, kahaan park hua, kitni der ruka?” In teen sawaalon ko ek saath jodne wali class `ParkingTicket` hai.

## 1. Jagah kaun dhoondhta hai?

```mermaid
classDiagram
    direction TB
    class ParkingLot {
        <<Singleton>>
        +getInstance(name)$ ParkingLot
        +parkVehicle(vehicle) ParkingTicket
        +exitVehicle(licencePlate, payment)
    }
    class ParkingFloor {
        -int floorNo
        +getAvailableSpot(vehicle) ParkingSpot
    }
    class ParkingSpot {
        -String spotId
        -VehicleType spotType
        -SpotStatus status
        +canFit(vehicle) boolean
        +park(vehicle)
        +free()
    }
    class ParkingTicket {
        -String ticketId
        -LocalDateTime entryTime
        -LocalDateTime exitTime
        +markExit()
        +getDurationMinutes() long
    }
    class Vehicle {
        <<abstract>>
        #String licencePlate
        #VehicleType type
    }
    ParkingLot o-- "0..*" ParkingFloor : floors
    ParkingFloor o-- "0..*" ParkingSpot : spots
    ParkingLot --> "0..*" ParkingTicket : activeTickets
    ParkingTicket --> "1" ParkingSpot : kahaan
    ParkingTicket --> "1" Vehicle : kaun
    ParkingSpot --> "0..1" Vehicle : abhi parked
    Vehicle <|-- MotorCycle
    Vehicle <|-- Car
    Vehicle <|-- Truck
```

**Gate pe teen sawaal yaad rakho**

- **Kaun aaya?** Gaadi ka number dekho. Agar uska active ticket hai, toh dobara entry nahi milegi.
- **Kahaan lagegi?** Har floor par pehla khaali spot dhoondo jiska type gaadi se exactly match kare. Car ke liye khaali LARGE spot bhi nahi chalega.
- **Kaise yaad rahega?** Ticket mein gaadi, spot aur entry time hain. Number plate se `activeTickets` map mein ticket milta hai.

### UML symbols kaise yaad rakhein?

**Simple arrow ko aise padho — ticket se gaadi tak jaa sakte ho.**

```text
ParkingTicket ───> 1 Vehicle       (kaun?)
ParkingTicket ───> 1 ParkingSpot   (kahaan?)
```

`ParkingTicket` mein dono ke references hain.

```java
private Vehicle vehicle;
private ParkingSpot spot;
```

`ticket.getVehicle()` se gaadi milti hai aur `ticket.getSpot()` se jagah. Gaadi ko ticket ka reference rakhna zaroori nahi. Isliye arrow ek hi taraf hai.

| Symbol | Relationship | Hinglish shortcut | Example |
| --- | --- | --- | --- |
| `───>` | Association | Main tumhe jaanta hoon | ParkingTicket → Vehicle |
| `◇───` | Aggregation | Mere paas tum ho, tum alag bhi reh sakte ho | ParkingLot ◇── ParkingFloor |
| `◆───` | Composition | Tum mera hissa ho, mere saath hi khatam hote ho | Order ◆── OrderLine (alag example) |
| `───▷` | Inheritance | Main tumhara ek type hoon | Car extends Vehicle |
| `- - >` | Dependency | Kaam ke liye mujhe tumhari zaroorat padti hai | ParkingLot uses FeeCalculator |
| `- - ▷` | Realization | Main tumhara contract follow karta hoon | CardPayment implements PaymentStrategy |

**Diamond kis taraf?** Puri cheez ki taraf. `ParkingLot ◇── 0..* ParkingFloor` mein ek lot ke zero ya kai floors ho sakte hain. `1` matlab exactly ek, aur `0..1` matlab zero ya ek.

**Quick recall** — Association = Knows-A · Aggregation = Has-A · Inheritance = Is-A

## 2. Bill kaun banata hai aur paise kaun leta hai?

```mermaid
classDiagram
    direction TB
    ParkingLot --> ParkingTicket : plate se ticket
    ParkingLot ..> FeeCalculator : bill banao
    FeeCalculator ..> ParkingTicket : kitni der
    ParkingLot ..> PaymentStrategy : paise lo
    class FeeCalculator {
        +calculate(ticket)$ double
    }
    class PaymentStrategy {
        <<interface>>
        +pay(amount) void
    }
    PaymentStrategy <|.. CashPayment
    PaymentStrategy <|.. CardPayment
```

**Ek lot, do payment options.** Singleton se wahi parking lot milta hai. Strategy se exit par cash ya card choose karte hain.

| Gaadi | VehicleType | Har shuru hue ghante ka rate |
| --- | --- | ---: |
| MotorCycle | SMALL | ₹20 |
| Car | COMPACT | ₹40 |
| Truck | LARGE | ₹60 |

## 3. Ek car ki kahaani

```mermaid
sequenceDiagram
    participant M as Main
    participant L as ParkingLot
    participant F as ParkingFloor
    participant S as ParkingSpot
    participant T as ParkingTicket
    participant B as FeeCalculator
    participant P as CardPayment
    M->>L: parkVehicle(car)
    L->>F: getAvailableSpot(car)
    F->>S: canFit(car)
    S-->>F: true
    F-->>L: B1-03
    L->>S: park(car)
    L->>T: Naya ticket banao
    L->>L: Plate se ticket save karo
    L-->>M: Ticket
    Note over M,P: 61 minute baad
    M->>L: exitVehicle(plate, card)
    L->>T: markExit()
    L->>B: calculate(ticket)
    B->>T: getDurationMinutes()
    T-->>B: 61
    B-->>L: 2 x 40 = 80
    L->>P: pay(80)
    L->>S: free()
    L->>L: Active ticket hatao
```

**Khud se test karo.** Car sirf 5 minute ruki toh kitna bill? ₹40, kyunki minimum ek ghanta lagta hai. Payment ke baad kya badla? Spot OCCUPIED se AVAILABLE hua aur plate ki entry map se hat gayi.
