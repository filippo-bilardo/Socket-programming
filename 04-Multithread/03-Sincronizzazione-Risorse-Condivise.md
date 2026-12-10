# 3. Sincronizzazione e risorse condivise

## Introduzione
Questa guida applica ai server TCP i concetti introdotti nella [guida sui thread Java](01-Multithreading-Java.md). Leggi anche il [server con un gestore per client](02-Server-Multithreaded.md). Gli esempi richiedono JDK 11+; ogni classe pubblica va salvata nel file omonimo e compilata con `javac -encoding UTF-8 NomeClasse.java`. Le classi di supporto non hanno un `main`.

**Obiettivi:** individuare dati condivisi, scegliere un lock comune, mantenere invarianti e separare la gestione dei dati dalle operazioni di rete. Pool, timeout, errori e arresto sono nella [guida avanzata](04-Multithreading-Avanzato.md).

Un socket assegnato a un unico gestore è una risorsa di quel gestore. Una lista di utenti, la disponibilità di posti e i contatori del server sono invece condivisi. Anche una variabile locale può contenere il riferimento a un oggetto usato da altri thread.

## Teoria

### 1. Riconoscere lo stato condiviso

Quando più thread lavorano contemporaneamente sugli stessi dati, possono comparire problemi diversi:

- **Race condition:** il risultato dipende dall'ordine, non prevedibile, con cui i thread eseguono le operazioni.
- **Perdita di aggiornamenti:** due thread leggono lo stesso valore e poi lo aggiornano; l'ultimo a scrivere sovrascrive il lavoro dell'altro.
- **Visibilità:** un thread può non osservare subito una modifica eseguita da un altro, se l'accesso non è coordinato correttamente.
- **Incoerenza dei dati:** più valori che devono rispettare una relazione possono essere osservati o modificati solo in parte.
- **Contesa e deadlock:** la sincronizzazione può rallentare i thread; lock acquisiti in ordini incompatibili possono bloccarli per sempre.

La sincronizzazione protegge quindi non solo una singola variabile, ma anche le invarianti che devono rimanere vere. Va applicata agli accessi concorrenti in lettura e scrittura, scegliendo con attenzione la porzione di codice da proteggere.

### 2. Il Problema della Race Condition

Una race condition si verifica quando il risultato di un'operazione dipende dall'interleaving dei thread. Anche se `count++` sembra un'istruzione singola, in realtà comporta tre passaggi: leggere `count`, calcolare il nuovo valore e scriverlo. Due thread possono quindi leggere entrambi lo stesso valore e perdere un incremento.

```java
// PROBLEMA: Accesso non sincronizzato
public class UnsafeCounter {
    private int count = 0;  // Risorsa condivisa

    public void increment() {
        count++;  // Non atomico! Leggi → Modifica → Scrivi
    }

    public int getCount() {
        return count;
    }
}
```

Per esempio, se `count` vale `0`, il thread A e il thread B possono leggere entrambi `0`, calcolare `1` e scrivere `1`: il valore finale sarà `1` invece di `2`. Il problema non si presenta necessariamente a ogni esecuzione, perciò può essere difficile da riprodurre. Anche `getCount()` deve essere coordinato con le scritture: altrimenti il chiamante non ha una garanzia di osservare il valore aggiornato.

### 3. Esclusione reciproca con synchronized

La parola chiave `synchronized` fa acquisire al thread il monitor dell'oggetto prima di entrare nel metodo e lo rilascia quando esce, anche se si verifica un'eccezione. Un solo thread alla volta può entrare in una sezione protetta dallo stesso monitor. Sincronizzare anche `getCount()` assicura che lettura e scrittura usino lo stesso monitor, garantendo coordinamento e visibilità.

La protezione funziona solo se tutti gli accessi concorrenti al dato rispettano lo stesso lock. Inoltre, sezioni sincronizzate troppo ampie causano attesa e riducono la concorrenza. Evitare di acquisire più lock in ordini diversi: per esempio, A prende il lock X e attende Y mentre B prende Y e attende X; entrambi restano bloccati (deadlock).

```java
/** Incremento e lettura acquisiscono il monitor della medesima istanza. */
public class SafeCounter {
    private int count = 0;

    // Metodo sincronizzato
    public synchronized void increment() {
        count++;
    }

    public synchronized int getCount() {
        return count;
    }
}
```

### 4. Lock Espliciti (ReentrantLock)

`ReentrantLock` offre un controllo più flessibile, ma richiede di rilasciare il lock esplicitamente. Il blocco `finally` è essenziale: senza di esso, un'eccezione potrebbe lasciare il lock acquisito e impedire agli altri thread di proseguire. Anche con i lock espliciti valgono i rischi di contesa e deadlock.

```java
/** Lock esplicito: il finally ne garantisce il rilascio anche in caso di eccezione. */
import java.util.concurrent.locks.ReentrantLock;

public class CounterWithLock {
    private int count = 0;
    private final ReentrantLock lock = new ReentrantLock();

    public void increment() {
        lock.lock();
        try {
            count++;
        } finally {
            lock.unlock();  // Sempre rilasciare il lock
        }
    }

    public int getCount() {
        lock.lock();
        try {
            return count;
        } finally {
            lock.unlock();
        }
    }
}
```

### 5. Esempio Pratico: Server con Statistiche Condivise

Le statistiche condividono un'unica sezione critica: `totalConnections` e `activeConnections` vengono aggiornate insieme, così una stampa non legge uno stato intermedio. Tutti i metodi che leggono o modificano queste variabili devono usare `statisticsLock`. In un server reale, inoltre, la disconnessione va registrata anche se la gestione della connessione termina con un'eccezione, e il contatore delle connessioni attive non deve scendere sotto zero.

La seguente classe di supporto completa va salvata nel file `ServerWithStatistics.java`. Non apre socket: ciascun gestore chiama `recordConnection()` all'inizio e `recordDisconnection()` nel proprio `finally`, una sola volta. Il totale conta qui i gestori iniziati, non i socket ancora in coda.

```java
/** Statistiche coerenti: tutti gli accessi ai due campi usano lo stesso lock. */
public class ServerWithStatistics {
    private long totalConnections;
    private long activeConnections;
    private final Object statisticsLock = new Object();

    public void recordConnection() {
        synchronized (statisticsLock) {
            totalConnections++;
            activeConnections++;
        }
    }

    public void recordDisconnection() {
        synchronized (statisticsLock) {
            if (activeConnections == 0) {
                throw new IllegalStateException("Nessun gestore attivo da rimuovere");
            }
            activeConnections--;
        }
    }

    public String snapshot() {
        synchronized (statisticsLock) {
            // Entrambi i valori appartengono allo stesso istante logico.
            return "Totali: " + totalConnections + "; attive: " + activeConnections;
        }
    }

    public void printStatistics() {
        String message = snapshot();
        // La console può essere lenta: non mantenerla nella sezione critica.
        System.out.println(message);
    }
}
```

Non si espongono riferimenti a strutture interne modificabili. La costruzione dello snapshot avviene sotto lock, mentre stampa e invio sulla rete avvengono dopo averlo rilasciato.

### 6. Atomicità, visibilità e invarianti

| Strumento | Uso adatto | Limite |
| --- | --- | --- |
| `synchronized` | Proteggere uno o più campi e una sequenza controllo/aggiornamento | Tutti gli accessi devono usare lo stesso monitor |
| `ReentrantLock` | Esclusione con acquisizione interrompibile o con timeout | Il rilascio va scritto in `finally` dopo l'acquisizione riuscita |
| `volatile` | Pubblicare un flag, per esempio una richiesta di arresto | Non rende atomico `count++` e non sblocca da solo una lettura di rete |
| `AtomicInteger` | Incrementare un contatore indipendente | Più variabili atomiche non formano una transazione |
| `ConcurrentHashMap` | Registro con operazioni atomiche come `putIfAbsent` | `containsKey` seguito da `put` rimane una sequenza separata |

Il rilascio di un monitor rende visibili le scritture a chi acquisisce successivamente lo stesso monitor. Un metodo di istanza `synchronized` usa `this`; uno `static synchronized` usa l'oggetto `Class`. Bloccare istanze diverse non coordina i relativi thread.

Un'invariante è una proprietà che deve restare vera: per il dispenser `0 <= ultimoCompletato <= ultimoAssegnato`; per le prenotazioni un posto ha al massimo un titolare. Proteggi insieme controllo, aggiornamento e costruzione della risposta. Il metodo seguente è un frammento da inserire nella classe che possiede la mappa e un `Object lockPosti` condiviso:

```java
// Frammento di metodo: posti e lockPosti sono campi della stessa istanza condivisa.
public boolean prenota(String posto, String utente) {
    synchronized (lockPosti) {
        if (posti.containsKey(posto)) return false;
        posti.put(posto, utente); // Nessun altro thread può inserirsi tra i due passi.
        return true;
    }
}
```

Per una semplice mappa concorrente si può usare invece `putIfAbsent(posto, utente) == null`. Se l'operazione riguarda più posti o un contatore separato, serve coordinare l'intero insieme. Due letture separate, anche se singolarmente sincronizzate, non costituiscono uno snapshot comune.

### 7. Collezioni, broadcast e ordine dei lock

Con `Collections.synchronizedList`, `add` e `remove` sono protetti, ma l'iterazione deve acquisire il monitor della lista. Copia i destinatari sotto quel monitor, rilascialo e poi invia. Anche con una collezione concorrente resta necessario scegliere una semantica: gli utenti entrati dopo lo snapshot riceveranno i messaggi successivi.

```java
// Frammento da inserire in un metodo del server chat.
List<ClientHandler> destinatari;
synchronized (clients) {
    destinatari = new ArrayList<>(clients);
}
for (ClientHandler client : destinatari) {
    client.sendMessage(messaggio); // Metodo sincronizzato sul singolo destinatario.
}
```

Gli import del frammento sono `java.util.List` e `java.util.ArrayList`; `clients` è la lista condivisa. `ClientHandler` qui è il gestore della [chat](esercizi/d-ChatServer-Multithreaded/README.md), con `sendMessage`, non il gestore echo della guida precedente.

Un solo thread deve leggere da ciascun input. Più thread che scrivono sullo stesso output devono proteggere **il messaggio completo**, soprattutto per messaggi binari composti da più campi. Non basta che le singole scritture siano protette separatamente. Inizializza gli stream prima di pubblicare il gestore nel registro condiviso.

Evita di inviare sulla rete tenendo il lock globale della lista: un destinatario lento fermerebbe anche registrazioni e disconnessioni. Il lock dell'output del singolo destinatario può comunque far attendere i mittenti; una coda limitata per ogni destinatario è un'estensione, con una politica per i client lenti.

Se servono più lock, stabilisci un ordine comune. A che possiede X e attende Y, mentre B possiede Y e attende X, produce un deadlock. `sleep()` non rilascia il monitor e non corregge una race condition.

### 8. Attendere una condizione

Per produttori e consumatori preferisci una `BlockingQueue` con capacità fissata: `put()` attende spazio e `take()` attende dati. L'attesa rilascia le risorse interne necessarie agli altri partecipanti, senza un ciclo che spreca CPU. La capacità limita gli elementi in coda, non eventuali altre risorse possedute dal programma.

Con `wait()` acquisisci il monitor dell'oggetto, verifica la condizione con `while`, chiama `wait()` su quell'oggetto e usa `notifyAll()` dopo aver cambiato la condizione. Il risveglio non garantisce che la condizione sia ancora vera. Propaga `InterruptedException` oppure ripristina il flag ed esci. Trovi classi complete e protocollo di terminazione nella [sezione sul coordinamento](01-Multithreading-Java.md#10-coordinamento-wait-notifyall-e-blockingqueue).

## 🔗 Esempi di Riferimento

- Le classi `UnsafeCounter`, `SafeCounter`, `CounterWithLock` e `ServerWithStatistics` sono nelle sezioni della teoria: salva ciascuna nel file omonimo.
- [Esercizio b: Dispenser](esercizi/b-Dispenser/README.md) - Numeri progressivi distinti assegnati a client concorrenti.
- [Esercizio c: Prenotazioni](esercizi/c-Prenotazioni/README.md) - Controllo e assegnazione atomica di un posto.
- [Esempio: chat multithread](esempi/es05-ChatServer-Multithreaded/README.md) - Registro degli utenti condiviso e broadcast.
- Riferimenti: [Oracle: sincronizzazione e monitor](https://docs.oracle.com/javase/tutorial/essential/concurrency/locksync.html), [ReentrantLock](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/locks/ReentrantLock.html), [ConcurrentHashMap](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/ConcurrentHashMap.html), [Java Memory Model](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html).

## 💡 Best Practices, Tips & Tricks

- Per ogni dato condiviso stabilisci **un solo lock** che lo protegge, e documentalo.
- Tieni le sezioni critiche **brevi**: niente I/O di rete o su file mentre tieni un lock globale.
- Per il broadcast **copia i destinatari** sotto lock e invia fuori dal lock.
- Controllo e aggiornamento (per esempio "posto libero? allora assegnalo") devono stare nella **stessa sezione critica** o in un'unica operazione atomica (`putIfAbsent`, `compute`).
- Se usi più lock, acquisiscili sempre nello **stesso ordine** per evitare deadlock.
- Con `ReentrantLock` chiama `unlock()` in un blocco `finally`.

⚠️ **Errori comuni da evitare**:
- Considerare `volatile` sufficiente per un incremento.
- Pensare che una `ConcurrentHashMap` renda atomica una sequenza di `get` e `put`.
- Proteggere lo stesso dato con lock diversi in punti diversi del codice.

## 🧠 Verifica dell'Apprendimento

### Domande a Scelta Multipla

1. **Perché `volatile int contatore` non basta per rendere sicuro `contatore++`?**  
    a) Perché `volatile` funziona solo con i `long`  
    b) Perché l'incremento è un'operazione composta (lettura, somma, scrittura)  
    c) Perché `volatile` rallenta troppo il programma

2. **Quale monitor acquisisce un metodo `static synchronized`?**  
    a) Quello dell'istanza `this`  
    b) Quello dell'oggetto `Class` della classe  
    c) Nessuno: i metodi statici non si possono sincronizzare

3. **Perché si copia la lista dei destinatari prima di un broadcast?**  
    a) Per non eseguire I/O di rete mentre si tiene il lock globale  
    b) Perché le liste Java non si possono scorrere due volte  
    c) Per cifrare i messaggi

### Risposte alle Domande
1. **Risposta corretta: b)** `volatile` garantisce la visibilità, non l'atomicità: serve un lock o una variabile atomica.
2. **Risposta corretta: b)** Il lock è sull'oggetto `NomeClasse.class`, condiviso da tutte le istanze.
3. **Risposta corretta: a)** Un client lento bloccherebbe tutti gli altri thread in attesa del lock; la copia permette di inviare fuori dalla sezione critica.

### Proposte di Esercizi
- *Esercizio 1 (Facile):* Confronta `UnsafeCounter`, `SafeCounter` e `CounterWithLock` con quattro thread, ciascuno con 100000 incrementi. Avvia tutti i thread prima dei `join()`: le versioni protette devono dare 400000; quella errata può occasionalmente dare lo stesso risultato.
- *Esercizio 2 (Facile):* Applica `ServerWithStatistics` a un gestore e prova EOF ed eccezioni: ogni avvio deve avere una sola disconnessione registrata e alla fine le connessioni attive devono essere zero.
- *Esercizio 3 (Intermedio):* Svolgi [Dispenser](esercizi/b-Dispenser/README.md) e [Prenotazioni](esercizi/c-Prenotazioni/README.md): invia richieste concorrenti e verifica numeri distinti e una sola prenotazione riuscita per lo stesso posto.
- *Esercizio 4 (Avanzato):* Progetta una chat multicanale: registro utenti, stanze e ordine dei lock. Prova `/join`, `/leave`, `/list`, broadcast e uscita improvvisa, specificando i confini dei messaggi del protocollo.
- *Esercizio 5 (Avanzato):* Realizza un log condiviso: costruisci ogni record prima di acquisire il lock del file e proteggi la scrittura completa. Decidi quando aggiornare i contatori perché statistiche e file restino coerenti anche in caso di errore.

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](02-Server-Multithreaded.md)
- [➡️ Guida Successiva](04-Multithreading-Avanzato.md)
