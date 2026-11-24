/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.library.structures;

/**
 * Created by jonny on 03/12/16.
 */
public class Pair<K, V> {
    public K key;
    public V value;

    public Pair(K key, V value){
        setKey(key);
        setValue(value);
    }

    public K getKey(){
        return key;
    }
    public void setKey(K key){
        this.key = key;
    }
    public V getValue(){
        return value;
    }
    public void setValue(V value){
        this.value = value;
    }

    public boolean equals(Object object){
        if(object instanceof Pair){
            Pair other_pair = (Pair)object;
            return other_pair.getValue().equals(getValue()) && other_pair.getKey().equals(getKey());
        }
        return false;
    }

    public int hashCode(){
        return key.hashCode() * value.hashCode() * 17;
    }
}
