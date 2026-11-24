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

import simbiotics.utils.tools.Cloner;

/**
 * Created by jonny on 03/12/16.
 */
public class Tuple<K, V, L> {
    public K a;
    public V b;
    public L c;

    public Tuple(K a, V b, L c){
        setA(a);
        setB(b);
        setC(c);
    }

    public K getA(){
        return a;
    }
    public void setA(K a){
        this.a = a;
    }
    public V getB(){
        return b;
    }
    public void setB(V b){
        this.b = b;
    }
    public L getC(){
        return c;
    }
    public void setC(L c){
        this.c = c;
    }

    public boolean equals(Object object){
        if(object instanceof Tuple){
            Tuple other_pair = (Tuple)object;
            return other_pair.getB().equals(getB()) && other_pair.getA().equals(getA()) && other_pair.getC().equals(getC());
        }
        return false;
    }

    public int hashCode(){
        return a.hashCode() * b.hashCode() * c.hashCode() * 17;
    }

    public Tuple<String, String, String> getCopy(){
        return new Tuple(Cloner.clone(a), Cloner.clone(b), Cloner.clone(c));
    }
}
