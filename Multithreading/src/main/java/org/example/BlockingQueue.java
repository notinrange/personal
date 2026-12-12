package org.example;

import java.util.LinkedList;
import java.util.Queue;

public class BlockingQueue {
    private Queue<Integer>q;
    private  int capacity;
    public BlockingQueue(int cap){
        q = new LinkedList<>();
        capacity = cap;
    }

    public boolean add(int item) throws InterruptedException {
        synchronized (q){
            while(q.size()==capacity){
                q.wait();
            }
            q.add(item);
            q.notifyAll();
            return true;
        }
    }
    // maan lo ek thread aati h lock lagati h aur remove method calll karti aur method q ka size 0 toh kya hi remove karegi aur woh critical section mein fas gya h aur baaki thread bhi ab add/remove method ka use nahi kar pa rahe h toh isliye humne wait aur notifyALL method ka use kiya h.
    // why we are using while in instead of if?
    // because agar same ig mein woh ek baar hi q.size()==capacity check karega aur for multiple thread2 but while mein har ek thread ke liye condition check hogi.  
    public int remove() throws InterruptedException {
        synchronized (q){
            while(q.isEmpty()){
                q.wait();// adder1 // adder2
            }
            int element = q.poll();
            q.notifyAll();
            return element;
        }
    }
}
