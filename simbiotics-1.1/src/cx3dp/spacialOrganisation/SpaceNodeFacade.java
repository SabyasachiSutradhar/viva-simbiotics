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

import cx3dp.parallelization.communication.Hosts;
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.utilities.HashT;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.plugs.base.Exporter;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;

public class SpaceNodeFacade implements SpatialOrganizationNode {

	// static members
	public static int checked = 0;
	public static int checkedIntense = 0;
	public static int taken = 0;
	public static int neighbours = 0;
	public static int neighbours_range = 0;
	public static final long serialVersionUID = -3505291253427014257L;
	public static final int verlet_update = SimbioticsConfig.verlet_update;

	public static double future_maxradius = 0;
	public static double current_max_radius = 0;

	// instance members
	private long obj_ref;
	private transient HashT<Long, PhysicalNode> current_physicalnodes;
	private transient HashT<Long, PhysicalNode> current_range_physicalnodes;
	private transient double last_update_time = -1;
	private transient double last_update_time_range = -1;

	/** Constructors **/
	public SpaceNodeFacade(){}
	public SpaceNodeFacade(ObjectReference obj_ref){
		this.obj_ref = obj_ref.address;
	}

	/** Get neighbours of this SpaceNode **/
	public Collection<PhysicalNode> getNeighbours(){
		if(last_update_time + verlet_update * Constants.get("TIME_STEP") < World.getInstance().getWorldTime() || current_physicalnodes == null)
			updateDependenciesIgnoreTimestep();
		return current_physicalnodes.values();
	}
	public Collection<PhysicalNode> getNeighbours(double range){
		if(last_update_time_range + verlet_update * Constants.get("TIME_STEP") < World.getInstance().getWorldTime() || current_range_physicalnodes == null)
			updateDependenciesIgnoreTimestep(range);
		return current_range_physicalnodes.values();
	}

	/** Get a new instance of a SpaceNodeFacade with a given position and PhysicalNode **/
	public SpaceNodeFacade getNewInstance(double[] position, PhysicalNode physical_node){
		if(!Hosts.isOnLocalHost(getObjectRef().getPartitionId().getHost())){
			PartitionAddress p_address = getObjectRef().getPartitionId();
			String node_host = p_address.getHost();
			String local_host = Hosts.getLocalHost();
			System.out.println("SpaceNodeFacade.getNewInstance() : Error! node is not on local host. [local host: " + local_host + "][node host: " + node_host + "]");
		}

		AbstractPartitionManager pm = PartitionManagerResolver.I().resolve(getObjectRef());
		ObjectReference obj_ref = pm.generateObjectAddress(position);

		SpaceNodeFacade so_node = new SpaceNodeFacade(obj_ref);
		physical_node.setSoNode(so_node);

		pm.insert(getObjectRef(), obj_ref, physical_node);

		return so_node;
	}

	/** Generate the initial SpaceNode at a given povray and PhysicalNode **/
	public static SpaceNodeFacade getInitialNode(double[] position, PhysicalNode userObject){
		AbstractPartitionManager pm = PartitionManagerResolver.I().getByCoordinate(position);
		if(pm == null)
			System.out.println("SpaceNodeFacade.getInitialNode() : Error! Can not find partition manager for position ["+ Exporter.formatDoubleArray(position)+"]");
		ObjectReference obj_ref = pm.generateObjectAddress(position);
		pm.insert(null, obj_ref, userObject);
		return new SpaceNodeFacade(obj_ref);
	}

	/** Get the position of this SpaceNode **/
	public double[] getPosition(){
		ObjectReference obj_ref = getObjectRef();
		if(obj_ref == null)
            return null;
		return obj_ref.getPosition();
	}

	/** Get the PhysicalNode associated with this SpaceNode **/
	public PhysicalNode getUserObject(){
		long id = this.getID();
		PhysicalNode node;
		ObjectReference obj_ref = getObjectRef();
		AbstractPartitionManager pm = PartitionManagerResolver.I().resolve(obj_ref);
		node = pm.getPhysicalNode(obj_ref);

		if(node == null){
			for(AbstractPartitionManager pm2 : PartitionManagerResolver.I().getAllPartitions())
				if(pm2.getPhysicalNode(obj_ref) != null)
                    System.out.println("SpaceNodeFacade.getUserObject() : found geometry in different partition");

			if(node == null)
				if(World.getInstance().geometry_map.containsKey(id))
                    System.out.println("SpaceNodeFacade.getUserObject() : geometry exists but can't get it.");
		}
		return node;
	}

	/** Returns whether this SpaceNode is local to this partition **/
	public boolean isLocal(){
		return PartitionManagerResolver.I().isLocal(getObjectRef().partition_id);
	}

	/** Remove this SpaceNode **/
	public void remove(){
		PartitionManagerResolver.I().resolve(getObjectRef()).remove(getObjectRef());
	}

	/** Get the extracellular concentration of a Chemical **/
	public double getExtracellularConcentration(String id){
		AbstractPartitionManager p = PartitionManagerResolver.I().resolve(getObjectRef());
		return p.getDiffusionNode().getConcentration(id, getObjectRef().getPosition());
	}

	/** Get the extracellular concentration of a Chemical **/
	public double getSheppardConcentration(String id){
		AbstractPartitionManager p = PartitionManagerResolver.I().resolve(getObjectRef());
		return p.getDiffusionNode().getSheppardConcentration(id, getObjectRef().getPosition());
	}

	/** Get the extracellular concentration of a Chemical at a given position **/
	public double getExtracellularConcentration(String id, double[] location){
		AbstractPartitionManager p = PartitionManagerResolver.I().getByCoordinate(location);
		return p.getDiffusionNode().getConcentration(id, location);
	}

	/** Get the extracellular gradient of a Chemical **/
	public double[] getExtracellularGradient(String id){
		AbstractPartitionManager p = PartitionManagerResolver.I().resolve(getObjectRef());
		return p.getDiffusionNode().getGradient(id, getObjectRef().getPosition());
	}

	/** Modify the quantity of an extracellular substance **/
	public void modifyExtracellularQuantity(String id, double quantityPerTime){
		AbstractPartitionManager p = PartitionManagerResolver.I().resolve(getObjectRef());
		double deltaQ = quantityPerTime * Constants.get("TIME_STEP");
		p.getDiffusionNode().changeChemicalQuantity(id, deltaQ, getObjectRef().getPosition());
	}

	/** Get the extracellular concentration of a Chemical at a given position **/
	public void setExtracellularConcentration(String id, double concentration){
		AbstractPartitionManager p = PartitionManagerResolver.I().resolve(getObjectRef());
		p.getDiffusionNode().setConcentration(id, concentration, getObjectRef().getPosition());
	}

	/** Get the extracellular concentration of a Chemical at a given position **/
	public void setExtracellularQuantity(String id, double quantity){
		AbstractPartitionManager p = PartitionManagerResolver.I().resolve(getObjectRef());
		p.getDiffusionNode().setChemicalQuantity(id, quantity, getObjectRef().getPosition());
	}

	/** Get the DiffusionNode associated with this SpaceNode **/
	public AbstractDiffusionNode getDiffusionNode(){
		AbstractPartitionManager p = PartitionManagerResolver.I().resolve(getObjectRef());
		return p.getDiffusionNode().getDiffusionNodeByPosition(getObjectRef().getPosition());
	}

	/** Get the ObjectReference associated with this SpaceNode **/
	public ObjectReference getObjectRef(){
		return ORR.I().get(obj_ref);
	}

	/** Set the position of this SpaceNode **/
	public void setPosition(double[] pos){
		ORR.I().put(PartitionManagerResolver.I().resolve(getObjectRef()).move(getObjectRef(), pos));
	}

	/** Set the cell_radius of this SpaceNode **/
	public void setRadius(double radius){
		getObjectRef().setRadius(radius);
	}

	/** Get the cell_radius of this SpaceNode **/
	public double getRadius(){
		return getObjectRef().getRadius();
	}

	/** Get the volume of this SpaceNode **/
	public double getVolume(){
		AbstractPartitionManager p = PartitionManagerResolver.I().resolve(getObjectRef());
		return p.getDiffusionNode().getDiffusionNodeByPosition(getObjectRef().getPosition()).getVolume();
	}

	/** Add a physical bond to this SpaceNode **/
	public void addedPhysicalBond(PhysicalBond p){
		if(!isLocal()){
			SingleRemotePartitionManager pm = (SingleRemotePartitionManager)PartitionManagerResolver.I().resolve(getObjectRef());
			pm.addPysicalBond(p);
		}
	}

	/** Returns true if this SpaceNode needs to be processed **/
	public boolean shallIBeProcessed(){
		AbstractPartitionManager p = PartitionManagerResolver.I().resolve(getObjectRef());
		return p.shallIBeProcessed(getObjectRef());
	}

	public void updateDependenciesIgnoreTimestep(){
		keys = new ArrayList<>();
		current_physicalnodes = new HashT<>();
		AbstractPartitionManager pm = PartitionManagerResolver.I().resolve(getObjectRef());
		final double radius = getRadius();
		checkRadiusForMax(radius);

		pm.searchNeigbours(
				getObjectRef(),
				current_max_radius + radius,
				false,
				new IObjectReferenceSearchVisitor() {
					public void visit(ObjectReference obj_ref){
						AbstractPartitionManager p = PartitionManagerResolver.I().resolve(obj_ref.partition_id);
						PhysicalNode n = p.getPhysicalNode(obj_ref);
						if(n == null){
							System.out.println("SpaceNodeFacade.updateDependenciesIgnoreTimestep(): a neighbouring node is null [address=" + obj_ref.address + "]");
							return;
						}
						keys.add(obj_ref.address);
						current_physicalnodes.put(obj_ref.address, n);
					}
				});
		neighbours += current_physicalnodes.size();
		last_update_time = World.getInstance().getWorldTime();
	}
	public void updateDependenciesIgnoreTimestep(double range){
		keys_range = new ArrayList<>();
		current_range_physicalnodes = new HashT<>();
		AbstractPartitionManager pm = PartitionManagerResolver.I().resolve(getObjectRef());

		pm.searchNeigbours(
				getObjectRef(),
				range,
				true,
				new IObjectReferenceSearchVisitor() {
					public void visit(ObjectReference obj_ref){
						AbstractPartitionManager p = PartitionManagerResolver.I().resolve(obj_ref.partition_id);
						PhysicalNode n = p.getPhysicalNode(obj_ref);
						if(n == null){
							System.out.println("SpaceNodeFacade.updateDependenciesIgnoreTimestep(): a neighbouring node is null [address=" + obj_ref.address + "]");
							System.err.println("SpaceNodeFacade.updateDependenciesIgnoreTimestep(): a neighbouring node is null [address=" + obj_ref.address + "]");
							return;
						}
						keys_range.add(obj_ref.address);
						current_range_physicalnodes.put(obj_ref.address, n);
					}
				});

		neighbours_range += current_range_physicalnodes.size();
		last_update_time_range = World.getInstance().getWorldTime();
	}

	private transient ArrayList<Long> keys;
	private transient ArrayList<Long> keys_range;

	public ArrayList<Long> getNeighborKeys(){
		if(last_update_time + verlet_update * Constants.get("TIME_STEP") < World.getInstance().getWorldTime() || current_physicalnodes == null)
			updateDependenciesIgnoreTimestep();
		return keys;
	}

	/** Getters and setters **/
	public static void checkRadiusForMax(double d){
		future_maxradius = Math.max(future_maxradius, d);
		current_max_radius = Math.max(current_max_radius, future_maxradius);
	}
	public static void setNewMaxRadius(){
		current_max_radius = future_maxradius;
		future_maxradius = 0;
	}
	public long getID() {
		return obj_ref;
	}
	public PhysicalNode getNeigbour(Long k){
		return current_physicalnodes.get(k);
	}
	public AbstractPartitionManager resolveTest(){
		return PartitionManagerResolver.I().resolve(getObjectRef());
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	    Utility		         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public boolean equals(Object o) {
		if (!(o instanceof SpatialOrganizationNode))
			return false;
		SpatialOrganizationNode s = (SpatialOrganizationNode) o;
		return s.getID() == this.getID();
	}

	@Override
	public int hashCode() {
		return (new Long(obj_ref)).hashCode();
	}


	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void deserialize(DataInputStream is) throws IOException {
		obj_ref = is.readLong();
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException {
		os.writeLong(obj_ref);
	}
}
