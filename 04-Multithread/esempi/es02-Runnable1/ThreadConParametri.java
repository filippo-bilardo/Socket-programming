/**
 * Laboratorio: es02-Runnable1, ThreadConParametri.java. JDK 11+.
 * Guida di riferimento: ../../01-Multithreading-Java.md
 *
 * Obiettivo: passare parametri a un thread tramite il costruttore di una
 * classe che implementa Runnable. Il compito (Runnable) è separato dal
 * thread che lo esegue (Thread): lo stesso Runnable potrebbe essere
 * eseguito anche da un ExecutorService.
 *
 * Compilazione ed esecuzione:
 *   javac ThreadConParametri.java
 *   java ThreadConParametri
 *
 * Output atteso (circa 5 secondi; l'ordine delle righe dei due thread
 * può cambiare a ogni esecuzione perché lo decide lo scheduler):
 *   Avvio Thread Thread1
 *   Avvio Thread Thread2
 *   Primo thread (1/5)
 *   Secondo thread (1/3)
 *   Primo thread (2/5)
 *   Secondo thread (2/3)
 *   Primo thread (3/5)
 *   Secondo thread (3/3)
 *   Primo thread (4/5)
 *   Primo thread (5/5)
 */
public class ThreadConParametri implements Runnable {
    // Parametri del compito: final perché assegnati una sola volta nel costruttore
    // e poi soltanto letti dal thread (nessun problema di visibilità).
    private final String messaggio;
    private final int ripetizioni;

    public ThreadConParametri(String messaggio, int ripetizioni) {
        this.messaggio = messaggio;
        this.ripetizioni = ripetizioni;
    }

    /** Codice eseguito dal nuovo thread dopo start(). */
    @Override
    public void run() {
        // currentThread() restituisce il thread che sta eseguendo questo codice.
        System.out.println("Avvio Thread " + Thread.currentThread().getName());
        for (int i = 0; i < ripetizioni; i++) {
            System.out.println(messaggio + " (" + (i+1) + "/" + ripetizioni + ")");
            try {
                // sleep è un metodo statico della classe Thread che sospende
                // l'esecuzione del thread corrente per un determinato periodo
                // di tempo (in millisecondi).
                Thread.sleep(1000); // Pausa di 1 secondo
            } catch (InterruptedException e) {
                // Un altro thread ha chiamato interrupt(): il compito termina.
                System.out.println("Thread interrotto");
                return;
            }
        }
    }

    public static void main(String[] args) {
        // Il Runnable può essere creato separatamente...
        ThreadConParametri runnable1 = new ThreadConParametri("Primo thread", 5);
        // ...e passato al Thread insieme a un nome leggibile.
        Thread t1 = new Thread(runnable1, "Thread1");
        // Oppure creato direttamente nell'argomento del costruttore.
        Thread t2 = new Thread(new ThreadConParametri("Secondo thread", 3), "Thread2");

        // start() crea il nuovo thread e vi esegue run(); chiamare run()
        // direttamente eseguirebbe il codice nel thread main, in sequenza.
        t1.start();
        t2.start();
        // main termina subito, ma la JVM resta attiva finché t1 e t2
        // (thread non daemon) non hanno finito. Per attenderli: t1.join(); t2.join();
    }
}
