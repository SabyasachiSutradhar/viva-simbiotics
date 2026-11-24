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

import java.io.Serializable;

public class RingBuffer<Item> implements Serializable {
    /**
	 * 
	 */
	private static final long serialVersionUID = 2103170451641936365L;
	private Item[] a;            // queue elements
    private int N = 0;           // number of elements on queue
    private int first = 0;       // index of first element of queue
    private int last  = 0;       // index of next available slot

    // cast needed since no generic array creation in Java
    public RingBuffer(int capacity) {
        a = (Item[]) new Object[capacity];
    }
    public int size()        { return N;      }

    public  void enqueue(Item item) {
        a[last%a.length] = item;
        last = (last + 1);     // wrap-around
        first = Math.max(0, last-a.length);
        if(a.length>N)
        {
        	N++;
        }
    }
    
    public  void add(Item item) {
    	enqueue(item);
    }

    public int getFirst()
    {
    	return first;
    }
    
    public int length()
    {
    	return N;
    }
    
    public Item get(int i)
    {
    	return a[(first+i)%a.length];
    }
    
    
}
