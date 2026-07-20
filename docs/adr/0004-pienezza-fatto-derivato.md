# La pienezza del corso è un fatto derivato, non uno stato

Status: accepted

La pienezza di una séance è un **fatto derivato** dal conteggio delle prenotazioni CONFIRMED
(`count(CONFIRMED) >= maxParticipants`), non uno stato del corso. È già così che la fanno valere
`BookingPolicy` (check 8 → `COURSE_FULL`, «séance complète») e il catalogo pubblico
(`freePlaces = max − CONFIRMED`). Di conseguenza `CourseStatus.FULL` è **rimosso**: era ridondante e mai
settato.

`CourseStatus` resta il **ciclo di vita gestionale** del corso — `OPEN / COMPLETED / CANCELLED` — deciso
**manualmente dall'admin** via CRUD. `BookingPolicy` (check 3) rifiuta con `COURSE_NOT_OPEN` ogni séance il
cui stato non sia `OPEN`.

**Perché rimuovere `FULL`:**

- **Mai settato.** Nessun percorso applicativo scriveva `CourseStatus.FULL`: non esisteva transizione
  automatica a `FULL` quando la séance si riempiva. L'unico uso era la lettura in `BookingPolicy`
  (`status != OPEN`), soddisfatta identicamente da `COMPLETED`/`CANCELLED`.
- **Ridondante.** Duplicava un'informazione già calcolata dal conteggio dei CONFIRMED. Due fonti di verità
  per lo stesso concetto = rischio di incoerenza (uno stato `FULL` che non riflette il conteggio reale, o
  viceversa).
- **Messaggio sbagliato.** Una séance `FULL` veniva rifiutata da `BookingPolicy` come `COURSE_NOT_OPEN`
  («séance pas ouverte»), non come `COURSE_FULL` («séance complète»): collisione semantica tra «piena» e
  «non aperta».

**Perché `COMPLETED` e `CANCELLED` NON sono ridondanti** (a differenza di `FULL`): esprimono **decisioni
gestionali non derivabili** da nessun conteggio. Una séance conclusa o annullata è tale perché l'admin lo ha
deciso, non perché un contatore ha raggiunto una soglia. Restano quindi stati legittimi del ciclo di vita.

**Alternative scartate:**

- **Tenere `FULL` documentandolo come non-autoritativo** (la pienezza vera resta il conteggio): lascia in
  piedi la seconda fonte di verità e il messaggio sbagliato; il costo di manutenzione e il rischio di
  incoerenza superano il beneficio nullo (nessuno lo settava).
- **Ridefinire `FULL` con una semantica propria** (es. «chiusa manualmente dall'admin pur non essendo piena»):
  introdurrebbe un concetto nuovo non richiesto dal dominio; per «chiudere» una séance bastano già
  `COMPLETED`/`CANCELLED`.

**Applicazione:** rimosso `CourseStatus.FULL` da `model/CourseStatus.java`; nel seed (`data.sql`) la séance 6,
prima usata come esempio di stato non-OPEN via `FULL`, diventa `CANCELLED` (con le sue prenotazioni annullate
per coerenza). Il caso di rifiuto `COURSE_NOT_OPEN` resta coperto dalle séance 8 (`COMPLETED`) e 9/6
(`CANCELLED`); il caso «séance piena» reale resta la séance 5 (`OPEN` con CONFIRMED == max).
