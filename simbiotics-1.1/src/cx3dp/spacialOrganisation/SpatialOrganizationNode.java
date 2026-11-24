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

/**
 * Cleaned by Andreas Hauri 01.06.2010
 */
package cx3dp.spacialOrganisation;

import simbiotics.core.objects.PhysicalNode;
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.utilities.serialisation.CustomSerializable;

import java.io.Serializable;
import java.util.Collection;


/**
 * Interface to define the basic states of a node in the triangulation.
 * 
 * @author Dennis Goehlsdorf & Frederic Zubler
 *
 *
 * @param <T> The type of user objects associated with each node in the triangulation.
 */
public interface SpatialOrganizationNode extends Serializable, CustomSerializable {

	void setRadius(double radius);

	Collection<PhysicalNode> getNeighbours();

	SpatialOrganizationNode getNewInstance(double[] position, PhysicalNode userObject);

	double[] getPosition();

	PhysicalNode getUserObject();

	void setPosition(double[] pos);

	void remove();

	long getID();

	boolean isLocal();

	double getExtracellularConcentration(String id);

	double getExtracellularConcentration(String id, double[] location);

	double[] getExtracellularGradient(String id);

	void modifyExtracellularQuantity(String id, double quantityPerTime);

	double getVolume();

	AbstractDiffusionNode getDiffusionNode();

	ObjectReference getObjectRef();
	
	boolean shallIBeProcessed();

}
