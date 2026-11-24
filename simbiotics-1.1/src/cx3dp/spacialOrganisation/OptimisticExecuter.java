/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.spacialOrganisation;



public class OptimisticExecuter {

	public static void execute(iToExecute o){
		boolean s = false;
		while(!s){
			o.execute();
			if(o.check())
				s = true;
		}
	}
}
