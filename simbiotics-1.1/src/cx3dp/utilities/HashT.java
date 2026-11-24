/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.utilities;

import java.util.HashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class HashT<K, V> extends HashMap<K, V> {
    private static final long serialVersionUID = -9113001583286465791L;
    private ReadWriteLock rw_lock = new ReentrantReadWriteLock();
    private boolean has_changed = false;

    public HashT(){
        super();
    }

    public HashT(int capacity){
        super(capacity);
    }

    @Override
    public V put(K k, V v){
        rw_lock.writeLock().lock();
        V v2 = super.put(k, v);
        rw_lock.writeLock().unlock();
        has_changed = true;
        return v2;
    }

    @Override
    public V get(Object k){
        //rw_lock.readLock().lock();
        V v2 = super.get(k);
        //rw_lock.readLock().unlock();
        return v2;
    }

    @Override
    public V remove(Object k){
        rw_lock.writeLock().lock();
        V v2 = super.remove(k);
        rw_lock.writeLock().unlock();
        has_changed = true;
        return v2;
    }

    @Override
    public int size(){
        rw_lock.readLock().lock();
        int v2 = super.size();
        rw_lock.readLock().unlock();
        return v2;
    }


    public void writeLock(){
        rw_lock.writeLock().lock();
    }

    public void writeUnlock(){
        rw_lock.writeLock().unlock();
    }

    public void readLock(){
        rw_lock.readLock().lock();
    }

    public void readUnlock(){
        rw_lock.readLock().unlock();
    }

    public void startIteration(){
        rw_lock.readLock().lock();
    }


    public void stopIteration(){
        rw_lock.readLock().unlock();
    }


    public boolean getHaschanged(){
        boolean temp = has_changed;
        has_changed = false;
        return temp;
    }


}
