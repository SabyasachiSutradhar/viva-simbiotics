
/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

/**
 * Cleaned by Andreas Hauri 01.06.2010
 */
package cx3dp.simulation.commands;

import simbiotics.core.engine.SimbioticsConfig;
import cx3dp.parallelization.ObjectHandler.commands.AbstractSimpleCommand;

public class SpreadParametersCommand extends AbstractSimpleCommand<Boolean>
{
	private int gridresolution = 40;
	private int maxnodesperPM = 1000;
	private int globalmin=5000;


	public SpreadParametersCommand(){
		maxnodesperPM = SimbioticsConfig.max_nodes_per_pm;
		globalmin = SimbioticsConfig.global_min;
	}
	@Override
	public boolean apply() {
		SimbioticsConfig.max_nodes_per_pm = maxnodesperPM;
		SimbioticsConfig.global_min = globalmin;
		return false;
	}
	
}

