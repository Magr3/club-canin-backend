# Un account = un ruolo; ruolo derivato dal sottotipo

Status: accepted

I ruoli di sicurezza (ADMIN / COACH / USER) non sono un campo esplicito su `AppUser`: si **derivano** dall'account — `isAdmin` → `ROLE_ADMIN`; altrimenti dal sottotipo JPA (`Coach` → `ROLE_COACH`, `Member` → `ROLE_USER`). Convenzione: coach e member hanno sempre `isAdmin = false`, gli admin sono `AppUser` "nudi".

Ogni account ha quindi **esattamente un ruolo**. Una persona con più ruoli (es. coach che è anche responsabile) usa **account separati**.

**Perché:** il sottotipo Coach/Member è già la fonte di verità del "tipo" di utente; aggiungere un campo `role` lo duplicherebbe e potrebbe contraddirlo. Derivare evita dati incoerenti e mantiene l'invariante "un ruolo per account" senza logica di precedenza.

**Alternative scartate:** campo `enum Role` su AppUser (ridondante col sottotipo); entità `Role` many-to-many (flessibilità non necessaria: un account ha un solo ruolo).

**Limite noto (axe d'amélioration):** i dati anagrafici non sono condivisi tra account diversi della stessa persona.

**Applicazione (RBAC):** i ruoli derivati sono ora *fatti valere* con l'annotazione `@IsAdmin`
(`@PreAuthorize("hasRole('ADMIN')")`): le scritture amministrative del catalogo (`POST`/`PUT`/`DELETE` su
`/course`, `/course-type`, `/skill`, `/breed`, `/acquired-skill`) e l'intero CRUD degli account
(`AppUserController`, `MemberController`, `CoachController`, liste incluse) richiedono ADMIN → `403` per
USER/COACH. Restano invariate le GET pubbliche di catalogo e il flusso proprietario (`/dog/**`,
prenotazione/annullamento). Chiude il debito delle annotazioni di ruolo prima inutilizzate.

**Difesa dell'invariante — le tre gambe:** l'invariante «un account = un ruolo» non è solo convenzione, è
tenuto da tre presidi convergenti:

1. **Derivazione senza campo esplicito** (sopra): non esiste un `role` scrivibile da contraddire; il ruolo si
   calcola da `isAdmin` + sottotipo JPA.
2. **RBAC applicato** (sopra): le mutazioni degli account passano solo da endpoint `@IsAdmin`.
3. **Nessun percorso applicativo produce un sottotipo con `isAdmin = true`.** La registrazione
   (`security/AuthController` register) crea un `Member` con `setIsAdmin(false)`; i controller account
   (`AppUser`/`Member`/`CoachController`) **forzano** `setIsAdmin(false)` in create e **preservano** il valore
   esistente in update, **ignorando** il campo del body. Un `Coach`/`Member` non può quindi mai diventare
   admin per via API: gli admin nascono **solo dal seed**.

**Limite noto (axe d'amélioration):** nessun *CHECK constraint* a livello DB impone `isAdmin = false` sui
sottotipi `Coach`/`Member` (né l'unicità del ruolo). È una scelta consapevole: l'invariante è garantito dai
percorsi applicativi (le tre gambe sopra), non dallo schema. Una scrittura diretta sul database — fuori
dall'applicazione — potrebbe violarlo; il presidio DB resta un possibile irrobustimento futuro.
