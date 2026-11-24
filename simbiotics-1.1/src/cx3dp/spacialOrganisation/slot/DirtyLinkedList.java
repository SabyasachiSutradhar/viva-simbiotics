/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.spacialOrganisation.slot;

import java.util.ArrayList;


public class DirtyLinkedList<E> extends ArrayList<E>{


	public boolean add(E e)
	{
			return super.add(e);
	}
	
	
	@Override
	public boolean remove(Object o){
		return super.remove(o);
	}
	
	public boolean isDirty()
	{
		return false;
	}
	
	public void setDirty(){
//		dirtyTime = SimulationState.getLocal().simulationTime+Param.SIMULATION_TIME_STEP*2;
	}


	public E unlockedGet(int l) {
		return super.get(l);
	}
}
