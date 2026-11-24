/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.simulation.commands;

import cx3dp.parallelization.communication.Hosts;
import cx3dp.simulation.SimulationState;
import cx3dp.parallelization.ObjectHandler.commands.AbstractSimpleCommand;

public class GlobalObjectCounter extends AbstractSimpleCommand<Boolean>{

	private int totalcount=0;

	@Override
	public boolean apply() {
		int localcount = SimulationState.getLocal().totalObjectCount;
		if(Hosts.getPrevHost() !=null){
			GlobalObjectCounter c = new GlobalObjectCounter();
			c.totalcount = this.totalcount+localcount;
			c.remoteExecute(Hosts.getPrevHost());
		}
		else{
			GlobalObjectCounterSet s = new GlobalObjectCounterSet();
			s.tot = this.totalcount+localcount;
			s.apply();
		}
		
		return false;
	}

}

class GlobalObjectCounterSet extends AbstractSimpleCommand<Boolean>
{
	public int tot;
	private int hopcount =0;
	
	@Override
	public boolean apply() {
		
		SimulationState.totalGlobalObjectCount= tot;
		if(Hosts.getNextHost() !=null)
		{
			hopcount ++;
			remoteExecute(Hosts.getNextHost());
		}
		
		return false;
	}
	
}