/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.spacialOrganisation;


public interface Iterator {

	ObjectReference getCurrent();

	boolean isCurrentSane();
	
	boolean isAtEnd();

	void next();
}