//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    public static void main(String[] args) {
        Thread[] threads = new Thread[2];
        for (int j = 0; j < N_ITERATIONS; j++) {
            MyThread.value = 0;
            for (int i = 0; i < 2; i++) {
                threads[i] = new Thread(new MyThread());
                threads[i].start();
            }
            for (int i = 0; i < 2; i++) {
                try {
                    threads[i].join();
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        }
    }
}