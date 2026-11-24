/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.simulation.commands;

import cx3dp.parallelization.ObjectHandler.commands.AbstractSimpleCommand;
import cx3dp.parallelization.communication.SimpleResponse;
import cx3dp.simulation.SimulationState;

public class RequestStage extends AbstractSimpleCommand<SimulationState>
{
	/**
	 * 
	 */
	private static final long serialVersionUID = -3027596160438103731L;

	public RequestStage()
	{

	}
	@Override
	public boolean apply() {

		send(new SimpleResponse<SimulationState>(mailboxID,SimulationState.getLocal()));
		return false;
	}
	@Override
	public String toString()
	{
		return "request stage";
	}

}
