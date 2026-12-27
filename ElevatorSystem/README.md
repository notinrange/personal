# ElevatorSystem | Button se floor tak

**Bahar button dabaya toh kaunsi lift? Andar button dabaya toh kaunsa floor?**

## Interview mein shuru kaise karun?

**Bas 4 sawaal yaad rakho** — Kya banana hai? Kaise chalega? Kya galat ho sakta hai? Kitna load sambhaalna hai?

“Ek building mein multiple lifts maan loon? Pehle bahar se lift bulaane aur andar se floor choose karne ka farak clear karte hain.”

### Pehle interviewer se kya poochun?

Pehle do sawaal se shuru karo. Baaki details flow ke saath confirm karo.

| Sawaal | Is project mein kya maana hai? |
| --- | --- |
| Kitni lifts hain aur start kahaan se karti hain? | Demo mein E1 floor 1 aur E2 floor 8 se. Floor range validate nahi hoti. |
| Bahar passenger destination bataata hai ya direction? | Bahar floor aur UP/DOWN. Andar lift ID aur destination. |
| Nearest ka matlab distance hai ya waiting time? | Distance + pending stops. Tie mein list ki pehli lift. Actual travel time estimate nahi hota. |
| Requests chalte waqt bhi aayengi? | Main pehle requests queue karta hai, phir lifts ko ek-ek karke process karta hai. |
| Doors, capacity, emergency aur maintenance bhi model karne hain? | Demo sirf dispatch aur stops simulate karta hai. |

### Functional requirements (FR) — user kya kar sakta hai?

1. External call pe strategy se lift select karo. Internal request usi lift ko bhejo jisme passenger hai.
2. UP aur DOWN stops alag rakho. Same queue mein ek floor ki duplicate entry hatao.
3. Har stop pe current floor update karo aur display dikhao. Ek direction ke stops khatam hone par doosri queue dekho.

### Interview mein flow kaise bataun?

Floor 3 pe ↑ → controller → strategy → E1 select → 3 queue mein → E1 ke andar 6 dabaya → 6 bhi E1 ki queue mein → stops 3, phir 6.

**Ye do calls ka example hai.** Poore demo mein aur calls bhi hain. Unknown lift ID par `requestFloor()` chupchaap return karta hai. Zero lifts ke case mein external call ke liye guard nahi hai.

**Interviewer pooche “Floor 8 se floor 5 pe pickup hai, passenger ko UP jaana hai. Lift kis taraf chalegi?”** Pickup tak DOWN, uske baad passenger ke saath UP. Demo passenger ki direction se queue chunta hai. Is limitation ka actual trace neeche hai.

### Non-functional requirements (NFR) — system kitna bharosemand aur fast ho?

Ye design goals interviewer se confirm karo. Demo inki guarantee nahi deta.

| Quality | Kya poochna ya check karna hai? | Design pe kya asar padega? |
| --- | --- | --- |
| Fairness | Agar UP calls aati rahein toh DOWN passenger kitni der wait kare? | Abhi maximum wait ki guarantee nahi hai. Purani calls ko priority dene ke liye request time bhi rakhna padega. |
| Performance | Peak time mein kitni calls aur kitna pickup wait acceptable hai? | Abhi har call pe sab lifts scan hoti hain. Assignment time aur passenger wait alag measure karo. |
| Concurrency | Moving lift ko nayi call mile toh koi stop lose na ho. | Demo sequential hai. Live version mein har lift ki queue aur state updates ko ek order mein process karo. |

**Ab UML pe aao.** “Kaunsi lift?” ka jawab `DispatchStrategy` deti hai. “Agla stop?” ka jawab `ElevatorState` aur queues milkar dete hain.

## 1. Lift kaun chunta hai?

```mermaid
classDiagram
    direction TB
    class ElevatorController {
        +addElevator(elevator)
        +requestElevator(floor, direction)
        +requestFloor(elevatorId, floor)
        +processAll()
    }
    class DispatchStrategy {
        <<interface>>
        +findBest(elevators, request) Elevator
    }
    class Elevator {
        -int currentFloor
        +estimateCost(targetFloor) int
        +addRequest(req)
        +step()
    }
    class Request {
        -int floor
        -Direction direction
        -RequestType type
    }
    ElevatorController o-- "0..*" Elevator : elevators
    ElevatorController --> "1" DispatchStrategy : strategy
    DispatchStrategy <|.. NearestElevatorStrategy
    DispatchStrategy ..> Elevator : candidates
    DispatchStrategy ..> Request : input
    ElevatorController ..> Request : creates
    Elevator ..> Request : addRequest
```

| Button | Code | Kya hota hai? |
| --- | --- | --- |
| Bahar ↑ | `requestElevator(3, Direction.UP)` | EXTERNAL request hai. Strategy sab lifts ka cost compare karti hai. |
| Andar 6 | `requestFloor("E1", 6)` | INTERNAL request hai. Lift pehle se E1 hai, isliye seedha uski queue mein floor jaata hai. |

**Trick question — lift ki queue mein kya hai?** `TreeSet<Integer>` mein floor numbers hain. `addRequest(req)` direction aur floor padh leta hai. Lift poora `Request` object store nahi karti. Isliye `Elevator ..> Request` dependency hai.

## 2. UML ke arrows kaise yaad rakhein?

| Symbol | Relationship | Hinglish shortcut | Example |
| --- | --- | --- | --- |
| `───>` | Association | Tumhara reference rakhta hoon | Elevator → ElevatorState |
| `◇───` | Aggregation | Mere group mein ho, alag bhi reh sakte ho | ElevatorController ◇── Elevator |
| `◆───` | Composition | Tum mera hissa ho, tumhari zimmedaari meri | Elevator ◆── Display |
| `- - >` | Dependency | Kaam ke liye tumhari zaroorat hai | Elevator uses Request |
| `- - ▷` | Realization | Tumhara contract follow karta hoon | IdleState implements ElevatorState |
| `───▷` | Inheritance | Main tumhara ek type hoon | Car extends Vehicle (ParkingLotV2 se) |

**Diamond kis taraf?** Puri cheez ki taraf. `0..*` matlab zero ya kai, `1` matlab exactly ek.

```java
// Main.java
Elevator e1 = new Elevator("E1",1);
controller.addElevator(e1);

// Elevator ke constructor mein
this.display = new Display();
```

- **Khaali diamond** — E1 apne aap mein ek lift hai. Controller usse apni list mein register karta hai. Is grouping ko aggregation dikhaya hai.
- **Bhara diamond** — Har lift apna dedicated display banati hai. Is design mein display ko lift ka part maana hai. Sirf `new` dekh ke composition decide mat karo. Pehle dekho ki part ka owner kaun hai.

## 3. Lift ka agla stop kaun chunta hai?

```mermaid
classDiagram
    direction TB
    class ElevatorState {
        <<interface>>
        +handleRequest(elevator)
        +getStateName() String
    }
    Elevator --> "1" ElevatorState : state
    ElevatorState ..> Elevator : parameter
    ElevatorState <|.. IdleState
    ElevatorState <|.. MovingUpState
    ElevatorState <|.. MovingDownState
    Elevator *-- "1" Display : display
    Display ..> Elevator : show
```

**Ek hi pair ke beech do arrows kyun?** Pehle arrow ki direction padho.

```java
// Elevator.java
private ElevatorState state;
public void step(){
    state.handleRequest(this);
}

// ElevatorState.java
void handleRequest(Elevator elevator);
```

- **Elevator → ElevatorState** — Lift apni current state field mein rakhti hai. Ye association hai.
- **ElevatorState ⇢ Elevator** — Interface ko method declare karne ke liye `Elevator` type chahiye. Ye dependency hai. `step()` mein `this` wahi lift hai.
- **IdleState ⇢▷ ElevatorState** — `implements` dikha toh realization. Teeno concrete states bhi `Elevator` ko use karti hain. Diagram mein common dependency interface par ek baar dikhayi hai.

**Display pe bhi yahi sawaal lagao.** Lift apna display rakhti hai. Display ko floor aur state padhne ke liye `show(Elevator elevator)` mein lift milti hai. Isliye waapas aane wala arrow dependency hai.

| State | Shortcut | Agla stop |
| --- | --- | --- |
| IdleState | Dono queues bhari? Pehle UP | `upQueue` khaali ho toh DOWN dekho |
| MovingUpState | Chhota pehle | `upQueue.first()` se 3, 6, 9 |
| MovingDownState | Bada pehle | `downQueue.last()` se 7, 2 |

Har queue ek `TreeSet` hai. Ek hi queue mein 6 ka button teen baar dabao, pending stop ek hi rahega.

**Quick recall** — Strategy chunti hai **kaunsi lift**. State chunti hai **agla stop**.

## 4. Floor 5 ki kahaani

`Main.java` mein E1 floor 1 par hai aur E2 floor 8 par. Pehle saari requests queue hoti hain. Movement `processAll()` par shuru hoti hai.

**Cost = floor ki doori + UP queue ka size + DOWN queue ka size.** Sabse kam cost waali lift jeetti hai. Tie hua toh list mein pehli waali.

| Bahar se call | E1 ka cost | E2 ka cost | Kaun jeeta? |
| --- | --- | --- | --- |
| 3 ↑ | 2 + 0 = 2 | 5 + 0 = 5 | E1 |
| 7 ↓ | 6 + 1 = 7 | 1 + 0 = 1 | E2 |
| 5 ↑ | 4 + 1 = 5 | 3 + 1 = 4 | E2 |

```mermaid
sequenceDiagram
    participant M as Main
    participant C as ElevatorController
    participant S as NearestElevatorStrategy
    participant A as E1
    participant B as E2
    M->>C: requestElevator(5, UP)
    C->>S: findBest(elevators, req)
    S->>A: estimateCost(5)
    A-->>S: 5
    S->>B: estimateCost(5)
    B-->>S: 4
    S-->>C: E2
    C->>B: addRequest(req)
    Note over B: upQueue = [5], downQueue = [7]
    M->>C: requestFloor("E2", 2)
    C->>B: addRequest(internalReq)
    Note over B: upQueue = [5], downQueue = [2, 7]
```

**Khud se test karo.** E2 floor 8 par hai. Pehla stop 7 hoga ya 5?

**5 aayega.** Bahar ka ↑ passenger ki direction hai. Code uske basis par 5 ko UP queue mein daalta hai aur IdleState pehle UP dekhti hai. Isliye demo mein E2 ka route **8 → 5 → 7 → 2** hai. Pehle stop tak lift neeche jaati hai, lekin display par `MOVING_UP` dikhta hai.

**Last stop pe ek aur catch** — Dono queues khaali hote hi `processAllRequests()` ka loop ruk jaata hai. Moving state ko `IdleState` set karne ke liye ek aur `step()` chahiye. Isliye console mein IDLE ka message aane ke baad bhi `printStatus()` mein E1 ka state `MOVING_UP` aur E2 ka `MOVING_DOWN` dikhta hai.
