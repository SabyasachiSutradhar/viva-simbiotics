/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.utils.maths.odes;

/**
 * Interface used for defining a system of ODEs.
 * Defines the ODEs, the number of equations and the initial conditions.
 */
public interface OdeSystem {
	
	/** 
	 * Define a system of derivatives - </br>
	 * dy[0] = ..., dy[1] = ..., etc</br>
	 * then return dy[]
	 */
	double[] derivativeSystem(double x, double[] y);
	
    /**
     * Get the number of equations in the system
     * (Corresponding to the number in derivativeSystem)
     */
	int getNumberOfSpecies();

	
}
