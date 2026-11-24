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
import cx3dp.physics.diffusion.DiffusionAddress;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;

public interface AbstractPartitionManager extends Serializable {

	 boolean insert(ObjectReference closepoint, ObjectReference toinsert, PhysicalNode n);

	 ObjectReference move(ObjectReference ref,double[] new_coordinates);

	 void searchNeigbours(ObjectReference middle, double radius, boolean force_radius, IObjectReferenceSearchVisitor visitor);

	 void getAllInRangeOnThisManager(ObjectReference middle, double radius, boolean force_radius, IObjectReferenceSearchVisitor visitor);

	 int count();

	 PartitionAddress getAddress();

	 ObjectReference generateObjectAddress(double [] coordinates);

	 void remove(ObjectReference ref);
	 void introduceLayersToDepth(int i);
	 ArrayList<PartitionManager> split();

	 PhysicalNode getPhysicalNode(ObjectReference ref) ;

	 void removeLocaly();

	 void installLocaly();

	 AbstractDiffusionNode getDiffusionNode();

	 void changeAddress(ArrayList<DiffusionAddress> adds);

	 void clearCash();

	 boolean prefetch();

	 boolean shallIBeProcessed(ObjectReference objectRef);

	 Collection<PhysicalNode> getPhysicalNodes();

	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	 void deserialize(DataInputStream is) throws IOException;
	 void serialize(DataOutputStream os) throws IOException;

}