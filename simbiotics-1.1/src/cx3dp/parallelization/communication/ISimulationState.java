/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

/**
 * Cleaned by Andreas Hauri 01.06.2010
 */
package cx3dp.parallelization.communication;

import java.io.Serializable;

public interface ISimulationState extends Serializable{
	public void apply();
}
