/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.simulation.commands;

import cx3dp.parallelization.ObjectHandler.commands.AbstractSimpleCommand;
import cx3dp.simulation.SimulationState;

public class SpreadStage extends AbstractSimpleCommand<Boolean>
{
	/**
	 * 
	 */
	private static final long serialVersionUID = -3027596160438103731L;
	public SimulationState d;
	public SpreadStage(SimulationState d)
	{
		this.d = d;
	}
	@Override
	public boolean apply() {

		SimulationState.put(this.client,d);
		return false;
	}
	@Override
	public String toString()
	{
		return "spread stage";
	}

}
