/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.plugs.base;

import cx3dp.Param;
import cx3dp.physics.Volumen;
import cx3dp.spacialOrganisation.ObjectReference;
import cx3dp.spacialOrganisation.PartitionAddress;
import cx3dp.spacialOrganisation.SpaceNodeFacade;
import cx3dp.spacialOrganisation.SpatialOrganizationNode;
import cx3dp.utilities.HashT;
import cx3dp.utilities.Matrix;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Library;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.solvers.CollisionSolver;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.plugs.interfaces.iGeometry;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.tools.BondInstaller;

import java.awt.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.concurrent.CopyOnWriteArrayList;


/**
 * Superclass of all the physical objects of the simulation (<code>Sphere</code> and
 * <code>PhysicalCylinder</code>). It contains methods for different kinds of task:
 * (1) to organize discrete elements composing the same neuron, in a tree-like structure
 * (2) to communicate with the local biology module (<code>CellElement</code>)
 * (3) to run the (inter-object) physics
 * (4) to run intracellular diffusion of <code>IntracellularSubstances</code>.
 * <p>
 *
 * There are three different coordinates systems :
 * global : the global unique cartesian coordinates ([1,0,0], [0,1,0], [0,0,1])
 * local: the local coord (xAxis, yAxis, zAxis)
 * polar: cylindrical (for PhysicalCylinder) or spherical (for Sphere)
 * There exist methods to transform the polar (cylindrical/spherical) into a global
 * (cartesian) system, and for transform from global to local..
 *
 */
public abstract class Geometry extends PhysicalNode implements iGeometry, Serializable, Volumen {
    public static long id_counter = 0;

    public Agent agent;
    public long id;
    public double[] mass_location               = {0.0, 0.0, 0.0};
    public double[] mass_previous_location      = {0.0, 0.0, 0.0};
    public double[] mass_velocity               = {0.0, 0.0, 0.0};
    public double[] direction;
    public double birth_diameter;
    public double birth_mass = 1;
    public double pressure;
    public double new_pressure;
    public double mass = 1;
    public double density = 1;
    public double diam = 1;
    public double adherence = 1;
    public int[] wrapped;
    public Color color = Param.VIOLET;

    public BoundaryData boundary_information;
    public HashT<String, Chemical> intracellular_chemicals;

    public ArrayList<PhysicalBond> physical_bonds = new ArrayList<>();
    private CopyOnWriteArrayList<PhysicalBond> bonds_to_remove;
    private CopyOnWriteArrayList<PhysicalBond> bonds_to_add;

    public PhysicsSolver physical_system;
    public CollisionSolver collision_system;

    public double[] force = {0.0, 0.0, 0.0};
    public double[] future_force = {0.0, 0.0, 0.0};

    public ArrayList<String> force_immunity;
    private Object name;

    public void modifyIntracellularQuantity(String substance_id, double dQ){
        intracellular_chemicals.get(substance_id).changeQuantity(dQ);
    }

    public boolean haveIBondedWith(Geometry other_geometry){
        for(int i = 0; i < physical_bonds.size(); i++)
            if(physical_bonds.get(i).getOppositeGeometry(this).getId() == other_geometry.getId())
                return true;
        return false;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	   Constructors and copy        ////////////////////
    ////////////////////////////////////////////////////////////////////////

    public Geometry(String type) {
        this(type, null);
    }
    public Geometry(String type, Agent agent){
        super(type);
        setAgent(agent);
        setId(id_counter++);
        direction = new double[]{0.0, 0.0, 0.0};
        intracellular_chemicals = new HashT<String, Chemical>();
        setDiameter(Param.SPHERE_DEFAULT_DIAMETER);

        if(World.getInstance().hasPhysicsSolver())
            physical_system = World.getInstance().installPhysicsSolverInto(this);
        if(World.getInstance().hasCollisionSolver())
            collision_system = World.getInstance().installCollisionSolverInto(this);

    }
    public abstract Geometry getCopy();



    ////////////////////////////////////////////////////////////////////////
    ////////////////      Install, apply, remove        ////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Install the geometry to a specific agent and the World **/
    public void install(Agent agent){
        install(agent, true);
    }
    public void install(Agent agent, boolean install_locally){
        setAgent(agent);
        if(install_locally)
            installLocally();
    }

    /** Uninstall the geometry **/
    public void uninstall(){
        World.getInstance().removeGeometry(this);
    }

    /** Install the geometry to the World **/
    public void installLocally(){
        World.getInstance().addGeometry(this);
    }

    /** Remove the geometry from the World **/
    public void removeLocally(){
        World.getInstance().removeGeometry(this);
    }

    /** Apply the updated state **/
    public void apply(){
        if(bonds_to_remove != null){
            for(PhysicalBond bond : bonds_to_remove)
                physical_bonds.remove(bond);
            bonds_to_remove = new CopyOnWriteArrayList<>();
        }

        if(bonds_to_add != null){
            for(PhysicalBond bond : bonds_to_add)
                applyPhysicalBond(bond);
            bonds_to_add = new CopyOnWriteArrayList<>();
        }
    }

    public void updateSpatialOrganizationNodePosition(){
        so_node.setPosition(mass_location);
    }

    public void applyChangesOnChemicals(){
        for(Chemical s: intracellular_chemicals.values())
            s.applyCalculations();
    }
    public synchronized void applyForce(double[] force){
        applyForce(force, false);
    }
    public synchronized void applyForce(double[] force, boolean apply_pressure){
        future_force = Matrix.add(future_force, force);
        if(apply_pressure)
            new_pressure += Matrix.norm(force);
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	Geometry interface              ////////////////////
    ////////////////////////////////////////////////////////////////////////

    public abstract boolean containsPoint(double[] position);
    public abstract void setRadiusFromSurfaceArea(double s);
    public abstract double surfaceArea();
    public abstract double getSurfaceArea();


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Substances                  ////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void addIntracellularChemical(Chemical chemical){
        if(intracellular_chemicals == null)
            intracellular_chemicals = new HashT<>();
        intracellular_chemicals.put(chemical.getChemicalId(), chemical);
    }
    public void removeIntracellularChemical(Chemical chemical_id){
        intracellular_chemicals.remove(chemical_id);
    }
    public HashT<String, Chemical> getIntracellularChemicals() {
        return intracellular_chemicals;
    }
    public void setIntracellularChemicals(HashT<String, Chemical> substances) {
        this.intracellular_chemicals = (HashT<String, Chemical>)substances;
    }
    public void setIntracellularQuantity(String chemical_id, double amount){
        intracellular_chemicals.get(chemical_id).setQuantity(amount);
    }

    public double getIntracellularConcentration(String chemical_id) {
        Chemical s = intracellular_chemicals.get(chemical_id);
        if(s == null)
            return 0;
        else
            return s.getConcentration(this);

    }

    public double getIntracellularQuantity(String chemical_id) {
        Chemical s = intracellular_chemicals.get(chemical_id);
        if(s == null)
            return 0;
        else
            return s.getQuantity();

    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	Physical Bonds       			////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Simply adds the argument to the vector containing all the PhysicalBonds of this
     * PhysicalObject.*/
    public void addPhysicalBond(PhysicalBond pb){
        if(bonds_to_add == null)
            bonds_to_add = new CopyOnWriteArrayList<>();
        bonds_to_add.add(pb);

    }
    public void applyPhysicalBond(PhysicalBond pb){
        so_node.addedPhysicalBond(pb);
        physical_bonds.add(pb);
        pb.apply();
    }

    /** Simply removes the argument from the vector containing all the PhysicalBonds of this
     * PhysicalObject. */
    public void removePhysicalBond(PhysicalBond pb){
        if(bonds_to_remove == null)
            bonds_to_remove = new CopyOnWriteArrayList<>();
        bonds_to_remove.add(pb);
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	     Agent                      ////////////////////
    ////////////////////////////////////////////////////////////////////////

    public Agent getAgent(){
        return agent;
    }
    public void setAgent(Agent agent){
        this.agent = agent;
    }
    public <T> T getAgentCasted() throws ClassCastException, NullPointerException  {
        return (T)agent;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	Boundary Information 			////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void setBoundaryInformation(BoundaryData boundary_information){
        this.boundary_information = boundary_information;
    }
    public void clearBoundaryInformation(){
        this.boundary_information = null;
    }
    public BoundaryData getBoundaryData(){
        return boundary_information;
    }
    public boolean collidedWithBoundary(){
        return boundary_information != null;
    }
    public synchronized void wrapped(int axis, int mod){
        if(wrapped == null)
            wrapped = new int[3];
        wrapped[axis] += mod;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	Getters n setters               ////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Recursively get all of the geometries related to a single agent - checked array contains ID's of geometries which have been checked **/
    public ArrayList<Geometry> getFullBody(){
        return getFullBody(new ArrayList<Long>());
    }
    public ArrayList<Geometry> getFullBody(ArrayList<Long> checked){

        // if this geometry has already been checked, return null;
        if(checked.contains(getId()))
            return null;

        // add this geometry to the checked list
        checked.add(getId());

        // initialise the list of geometries to contain this geometry
        ArrayList<Geometry> geometries = new ArrayList<>();
        geometries.add(this);

        // loop through all bond partners, recursively add all geometries with the same agent id
        ArrayList<PhysicalBond> bonds = getPhysicalBonds();
        for(PhysicalBond bond : bonds){
            if(bond == null)
                continue;

            Geometry other_geometry = bond.getOppositeGeometry(this);
            if(other_geometry == null)
                continue;

            Agent agent = other_geometry.getAgent();
            if(agent.getID() == getAgent().getID()){
                ArrayList<Geometry> other_body = bond.getOppositeGeometry(this).getFullBody(checked);
                if(other_body == null)
                    continue;
                for(Geometry geometry_2 : other_body)
                    geometries.add(geometry_2);

            }
        }
        return geometries;
    }

    /** Recursively get all of the geometries related to a single agent - checked array contains ID's of geometries which have been checked **/
    public ArrayList<Geometry> getFullStructure(){
        return getFullStructure(new ArrayList<Long>());
    }
    public ArrayList<Geometry> getFullStructure(ArrayList<Long> checked){

        // if this geometry has already been checked, return null;
        if(checked.contains(getId()))
            return null;

        // add this geometry to the checked list
        checked.add(getId());

        // initialise the list of geometries to contain this geometry
        ArrayList<Geometry> geometries = new ArrayList<>();
        geometries.add(this);

        // loop through all bond partners, recursively add all geometries with the same agent id
        ArrayList<PhysicalBond> bonds = getPhysicalBonds();
        for(PhysicalBond bond : bonds){
            if(bond == null)
                continue;

            if(!bond.getBondType().equals("internal_bond"))
                continue;

            Geometry other_geometry = bond.getOppositeGeometry(this);
            if(other_geometry == null)
                continue;

            Agent agent = other_geometry.getAgent();
            ArrayList<Geometry> other_body = bond.getOppositeGeometry(this).getFullStructure(checked);
            if(other_body == null)
                continue;
            for(Geometry geometry_2 : other_body)
                geometries.add(geometry_2);

        }
        return geometries;
    }

    /** Checks whether a given geometry is in the same structure as this one **/
    public boolean inSameStructureAs(Geometry other_geometry){
        for(Geometry geometry : getFullStructure())
            if(geometry.getId() == other_geometry.getId())
                return true;
        return false;
    }

    /** Get the list of geometries which this is contacting **/
    public ArrayList<Geometry> getContactingGeometries(){
        ArrayList<Geometry> list = new ArrayList<Geometry>();
        for(PhysicalNode n : getNeighboringPhysicalNodes())
            if(n.isGeometric() && isContacting((Geometry) n))
                list.add((Geometry) n);
        return list;
    }

    @Override
    public void setSoNode(SpaceNodeFacade son){
        super.setSoNode(son);
        setMassLocation(son.getPosition());
        setSpaceNodeRadius();
    }

    public void setSpaceNodeRadius(){
        if(so_node == null)
            return;
        so_node.setRadius(diam / 2);
    }

    public int[] getWrapped(){
        if(wrapped == null) wrapped = new int[3];
        return wrapped;
    }
    public int getWrapped(int axis){
        if(wrapped == null) return 0;
        return wrapped[axis];
    }
    public void setDirection(double[] direction){
        this.direction = direction;
    }
    public double[] getDirection(){
        return direction;
    }
    public void setPressure(double pressure) {
        this.new_pressure = pressure;
    }
    public void addPressure(double pressure){
        this.new_pressure += pressure;
    }
    public double getNewPressure(){
        return new_pressure;
    }
    public double getPressure(){
        return pressure;
    }
    public void setBirthDiameter(double birthDiameter) {
        this.birth_diameter = birthDiameter;
    }
    public void setBirthMass(double birthMass) {
        this.birth_mass = birthMass;
    }
    public double getBirthDiameter(){ return birth_diameter; }
    public double getBirthMass(){ return birth_mass; }
    public double getAdherence(){
        return adherence;
    }
    public void setAdherence(double adherence){
        this.adherence = adherence;
    }
    public double[] getVelocity(){
        return mass_velocity;
    }
    public void setVelocity(double[] massVelocity){
        this.mass_velocity = massVelocity;
    }
    public void setId(long id){
        this.id = id;
    }
    public void setIdCounter(long id_counter){
        this.id_counter = id_counter;
    }
    public long getId(){
        return id;
    }
    public boolean isGeometric(){
        return geometric;
    }

    /** Returns the <code>java.awt.Color</code> used to draw this PhysicalObject in the GUI. */
    public Color getColor() {
        return color;
    }
    /** Sets the <code>java.awt.Color</code> used to draw this PhysicalObject in the GUI. */
    public void setColor(Color color) {
        this.color = color;
    }

    /** Returns a copy of the masslocation.*/
    public double[] getMassLocation(){
        return getSoNodePosition();
    }

    /** Returns a copy of the masslocation.*/
    public double[] getTemporaryMassLocation(){
        return mass_location;
    }

    /** Sets the new mass location which is applied to the SoNode position in PhysicsSolver.apply() **/
    public void setMassLocation(double[] mass_location) {
        this.mass_location = mass_location;
    }

    /** Returns the vector containing all the PhysicalBonds of this PhysicalObject.*/
    public ArrayList<PhysicalBond> getPhysicalBonds(){
        return (ArrayList<PhysicalBond>) physical_bonds.clone();
    }

    /** Sets the vector containing all the PhysicalBonds of this PhysicalObject.
     * This methof should not be used during the simulation. */
    public void setPhysicalBonds(ArrayList<PhysicalBond> physicalBonds){
        this.physical_bonds = (ArrayList<PhysicalBond>) physicalBonds.clone();
    }

    /** Equivelance **/
    @Override
    public boolean equals(Object o){
        if(!(o instanceof Geometry)) return false;
        return so_node.getID() == ((Geometry)o).so_node.getID();
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Parallelisation      		////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Get the dependencies of this geometry for parallelisation **/
    public void prefetchDependencies(){
        super.prefetchDependencies();

        ArrayList<PhysicalBond> dependant_bonds = new ArrayList<PhysicalBond>();
        for(int i = 0; i < physical_bonds.size(); i++){
            PhysicalBond pb = physical_bonds.get(i);
            if(pb == null)
                continue;
            if(pb.getOppositeGeometry(this) == null){
                dependant_bonds.add(pb);
                continue;
            }
        }

        for(int i = 0; i < dependant_bonds.size(); i++)
            physical_bonds.remove(dependant_bonds.get(i));

    }

    public void checkHostDependence(){
        super.checkHostDependence();

        synchronized(physical_bonds){
            for(int i = 0; i < physical_bonds.size(); i++){
                if(i >= physical_bonds.size()){
                    System.out.println("Geometry.checkHostDependence() : Error - Tried to get a physical bond at an index higher than bonds list length");
                    break;
                }

                // get the bond, exit if it's null
                PhysicalBond bond = physical_bonds.get(i);
                if(bond == null) continue;
                if(!bond.isAlive()) continue;

                // get partition address of the opposing node
                SpatialOrganizationNode node = bond.getOppositeSpatialOrganizationNode(so_node);
                ObjectReference obj_ref = node.getObjectRef();

                PartitionAddress partition_address = obj_ref.getPartitionId();

                // ensure their partition address is a depending host
                String host = partition_address.getHost();
                if(!host.equals(getHost()))
                    if(!depending_hosts.contains(host))
                        depending_hosts.add(host);
            }
        }
    }

    public ArrayList<PhysicalNode> getDependingNodes() {
        ArrayList<PhysicalNode> list = super.getDependingNodes();
        synchronized(physical_bonds){
            for(int i = 0; i < physical_bonds.size(); i++){
                PhysicalBond pb = physical_bonds.get(i);
                if(pb == null) continue;
                SpatialOrganizationNode n = pb.getOppositeSpatialOrganizationNode(so_node);
                String host = n.getObjectRef().getPartitionId().getHost();
                if(!host.equals(this.getHost())){
                    if(!depending_hosts.contains(host))
                        list.add(n.getUserObject());
                }
            }
        }
        return list;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException {

        // deserialize PhysicalNode
        super.deserialize(is);

        // deserialize this Geometry
        this.id = is.readLong();
        this.mass = is.readDouble();
        this.birth_mass = is.readDouble();
        this.diam = is.readDouble();
        this.setSpaceNodeRadius();
        this.birth_diameter = is.readDouble();
        this.pressure = is.readDouble();
        this.adherence = is.readDouble();
        this.color = new Color(is.readInt());

        // read velocity
        double x_velocity = is.readDouble();
        double y_velocity = is.readDouble();
        double z_velocity = is.readDouble();
        this.mass_velocity = new double[]{x_velocity, y_velocity, z_velocity};

        // read direction
        double x_direction = is.readDouble();
        double y_direction = is.readDouble();
        double z_direction = is.readDouble();
        this.direction = new double[]{x_direction, y_direction, z_direction};

        // deserialize PhysicalBonds
        int num_of_bonds = is.readInt();
        for(int i = 0; i < num_of_bonds; i++){
            String bond_type = is.readUTF();
            long other_geometry_id = is.readLong();
            long other_geometry_ref_address = is.readLong();
            double[] position = new double[3];
            position[0] = is.readDouble();
            position[1] = is.readDouble();
            position[2] = is.readDouble();
            double spring_constant = is.readDouble();
            World.getInstance().bonds_to_install.add(new BondInstaller(this, other_geometry_id, bond_type, other_geometry_ref_address, position, spring_constant));
        }

        // deserialize Agent
        String agent_type = is.readUTF();
        agent = Library.getAgent(agent_type).getCopy();
        agent.deserialize(is);
        agent.installBody(this);

        setId(is.readLong());
        setIdCounter(is.readLong());

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {

        // serialize PhysicalNode
        super.serialize(os);

        // serialize this Geometry
        os.writeLong(id);
        os.writeDouble(mass);
        os.writeDouble(birth_mass);
        os.writeDouble(diam);
        os.writeDouble(birth_diameter);
        os.writeDouble(pressure);
        os.writeDouble(adherence);
        os.writeInt(color.getRGB());
        os.writeDouble(mass_velocity[0]);
        os.writeDouble(mass_velocity[1]);
        os.writeDouble(mass_velocity[2]);
        os.writeDouble(direction[0]);
        os.writeDouble(direction[1]);
        os.writeDouble(direction[2]);

        // serialize PhysicalBonds
        os.writeInt(physical_bonds.size());
        for(PhysicalBond bond: physical_bonds){
            Geometry other_geometry = bond.getOppositeGeometry(this);
            os.writeUTF(bond.getBondType());
            os.writeLong(other_geometry.getId());
            os.writeLong(other_geometry.getSoNode().getObjectRef().address);
            os.writeDouble(other_geometry.getMassLocation()[0]);
            os.writeDouble(other_geometry.getMassLocation()[1]);
            os.writeDouble(other_geometry.getMassLocation()[2]);
            os.writeDouble(bond.getSpringConstant());
        }

        // serialize Agent
        os.writeUTF(agent.getType());
        agent.serialize(os);

        os.writeLong(id);
        os.writeLong(id_counter);
    }



    //--------------[Utils]-------------------------------------------------------------------------------------------------------------------------------------

    /** Systems **/
    public void setPhysicalSystem(PhysicsSolver physicsSolver){
        this.physical_system = physicsSolver;
    }
    public CollisionSolver getCollisionSystem(){
        return collision_system;
    }

    /** Forces **/
    public void addForceImmunity(String forceId){
        if(force_immunity == null) force_immunity = new ArrayList<String>();
        force_immunity.add(forceId);
    }
    public boolean feelsForce(String forceId){
        if(force_immunity == null) return true;
        return !force_immunity.contains(forceId);
    }



    /////////////////////////////////////////////////////////////////
    /////////          Geometry size changes                /////////
    /////////////////////////////////////////////////////////////////

    /**
     * Divide the geometry with a given volume ratio to split between the two geometries, and an direction of the split
     * @param volume_ratio  The volumne ratio (0 - 1) which describes how the volume is distributed between children geometries
     * @return              The child geometry
     */
    public abstract Geometry divide(double volume_ratio);



    //--------------[Physics]-------------------------------------------------------------------------------------------------------------------------------------

    /** Returns the force acting on the other geometry from this one **/
    public <T> double[] getForceOn(Geometry geometry){
        return collision_system.getForceOn(geometry, this);
    }

    /** Returns true if this is contacting other geometry **/
    public boolean isContacting(Geometry geometry){
        return collision_system.isContacting(geometry, this);
    }

    /** Run physics **/
    public boolean runPhysics(){
        return physical_system.runPhysics(this);
    }

    /** Apply physics **/
    public void applyPhysicsCalculations(){
        physical_system.applyPhysicsCalculations(this);
    }

    public void movePointMass(double force, double[] direction){
        double n = Matrix.norm(direction);
        if(n == 0)
            return;
        double factor = force * mass / n;

        future_force[0] += factor*(direction[0]);
        future_force[1] += factor*(direction[1]);
        future_force[2] += factor*(direction[2]);
    }

    public double[] getLastForce() {
        return force;
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	   Getters n' setters        	////////////////////
    ////////////////////////////////////////////////////////////////////////




    /**
     * Change the mass of this geometry by a given rate
     * @param rate  The RATE to change the mass by
     */
    public void changeMass(double rate){
        double dM = rate * Constants.get("TIME_STEP");
        setMass(getMass() + dM, true);
    }

    /**
     * Change the mass of this geometry by a given amount
     * @param amount    The AMOUNT to change the mass by
     */
    public void changeMassByAmount(double amount){
        setMass(getMass() + amount, true);
    }
    public void changeMassByAmount(double amount, boolean update_diameter){
        setMass(getMass() + amount, update_diameter);
    }
    /** Mass **/
    public double getMass(){
        return mass;
    }
    public void setMass(double mass){
        setMass(mass, true);
    }
    public void setMass(double mass, boolean update_diameter){
        this.mass = mass;
        if(update_diameter)
            setDiameterByTargetVolume(mass / density, false);
    }

    /** Density **/
    public double getDensity(){
        return density;
    }
    public void setDensity(double density){
        this.density = density;
    }
    public void setDensityByTargetMass(double target_mass){
        this.density = getVolume() / target_mass;
        setMass(target_mass, false);
    }
    public void setDensityByTargetDiameter(double target_diameter){
        this.density = ((4.0/3.0) * Math.PI * target_diameter*target_diameter*target_diameter/(2*2*2)) / getMass();
    }

    /** Volume **/
    public double getVolume() {
        return (4.0/3.0) * Math.PI * diam*diam*diam/(2*2*2);
    }
    public abstract void setDiameterByTargetVolume(double target_volume, boolean update_mass);
    public abstract void setBirthDiameterByTargetVolume(double target_volume);

    /** Diameter/radius **/
    public double getDiameter(){
        return diam;
    }
    public void setDiameter(double diameter){
        setDiameter(diameter, true);
    }
    public void setDiameter(double diameter, boolean update_mass){
        if(diameter == 0){
            if(isGeometric())
                System.out.println("Geomgetry.setDiameter = 0");
        }
        this.diam = diameter;
        setSpaceNodeRadius();
        if(update_mass)
            setMass((4/3) * Math.PI * Math.pow(diameter/2, 3), false);

    }
    /**
     * Change the diameter of this geometry by a given rate
     * @param rate  The RATE to change the diameter by
     */
    public void changeDiameter(double rate){
        double dD = rate * (Constants.get("TIME_STEP"));
        setDiameter(getDiameter() + dD);
    }
    public double getRadius() {
        return diam/2;
    }


    public double[] getForce(){
        return force;
    }


    public double[] getFutureForce(){
        return future_force;
    }
}

