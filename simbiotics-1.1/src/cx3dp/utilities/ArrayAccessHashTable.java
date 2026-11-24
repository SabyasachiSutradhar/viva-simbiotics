/*
Copyright (C) 2009 Frédéric Zubler, Rodney J. Douglas,
Dennis Göhlsdorf, Toby Weston, Andreas Hauri, Roman Bauer,
Sabina Pfister & Adrian M. Whatley.

This file is part of CX3D.

CX3D is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

CX3D is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with CX3D.  If not, see <http://www.gnu.org/licenses/>.
*/

package cx3dp.utilities;


import simbiotics.core.objects.PhysicalNode;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;


public class ArrayAccessHashTable implements Serializable {
    private ArrayList<PhysicalNode> nodes = new ArrayList<PhysicalNode>(100);
    private HashMap<Long, Integer> indexof = new HashMap<Long, Integer>(100);

    public ArrayAccessHashTable(){
        this(10000);
    }

    public ArrayAccessHashTable(int i){
        nodes = new ArrayList<PhysicalNode>(i);
        indexof = new HashMap<Long, Integer>(i);
    }

    public void put(Long l, PhysicalNode n){
        synchronized(this){
            int i = nodes.size();
            nodes.add(i, n);
            indexof.put(l, i);
        }
    }

    public void remove(long l){
        synchronized(this){
            Integer k = indexof.remove(l);
            if(k != null){
                nodes.set(k, null);
            }
        }
    }

    public boolean containsKey(long id){
        Integer k = indexof.get(id);
        if(k == null)
            return false;
        return true;
    }

    public PhysicalNode getByKey(long l){
        Integer k = indexof.get(l);
        if(k == null) return null;
        PhysicalNode c = nodes.get(k);
        return c;
    }

    public PhysicalNode get(int i){
        PhysicalNode c = nodes.get(i);
        if(c == null) return null;
        return c;
    }

    public int getInsertCount(){
        return nodes.size();
    }

    public int size(){
        return getInsertCount();
    }

    public ArrayList<PhysicalNode> getNodes(){
        return nodes;
    }

    public PhysicalNode getIfToBeProcessed(int i){
        return nodes.get(i);
    }
}
