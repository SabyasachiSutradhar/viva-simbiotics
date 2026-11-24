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

package cx3dp.spacialOrganisation.fixGrid;

import java.util.HashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class HTable<T> extends HashMap<Integer, T>{
	
	
	
	private static final long serialVersionUID = -9113001583286465791L;
	private ReadWriteLock rwlock = new ReentrantReadWriteLock();
	
	public void lockWrite()
	{
		rwlock.writeLock().lock();
	}
	
	
	public void unlockWrite()
	{
		rwlock.writeLock().unlock();
	}
	
	public void put(int i,T r )
	{
		super.put(i, r);
	}
	
	public T remove(int i)
	{
		return super.remove(i);
	}
	
	
	public T get(int i)
	{
		return super.get(i);
	}
	
}
