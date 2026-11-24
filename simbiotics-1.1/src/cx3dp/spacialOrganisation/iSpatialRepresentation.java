/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.spacialOrganisation;


import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

public interface iSpatialRepresentation {

	void insertNode(ObjectReference closePoint, ObjectReference toins);

	void searchRange(ObjectReference point, double radius, boolean force_radius, IObjectReferenceSearchVisitor visitor);

	int count();

	ObjectReference move(ObjectReference ref, double[] position);

	void remove(ObjectReference ref);

	void debug_print();

	Iterator getIterator();

	void installLocally();

	boolean shallIBeProcessed(ObjectReference r);
	
	boolean contains(ObjectReference r);

	void DebugCheckAllNodes_afterRemoval();

	int getCounter();

	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	void deserialize(DataInputStream is) throws IOException;
	void serialize(DataOutputStream os) throws IOException;
}