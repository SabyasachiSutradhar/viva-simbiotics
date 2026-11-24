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

package simbiotics.core.objects;

import simbiotics.library.chemistry.Chemical;
import cx3dp.gui.spacialOrganisation.DrawSlotGrid;
import simbiotics.core.model.World;
import cx3dp.spacialOrganisation.SpaceNodeFacade;
import cx3dp.utilities.HashT;
import cx3dp.utilities.serialisation.CustomSerializable;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;

public abstract class PhysicalNode implements Serializable, CustomSerializable {
    protected boolean geometric;
    public boolean awake = true;

    private static final long serialVersionUID = 7152423336619513468L;

    /* My anchor point in the neighboring system */
    public SpaceNodeFacade so_node;
    private double creation_time;

    public ArrayList<String> depending_hosts = new ArrayList<String>();

    protected String type;

    public String getType(){
        return type;
    }
    public PhysicalNode(String type){
        this.type = type;
        creation_time = World.getInstance().getWorldTime();
        geometric = true;
    }

    /**
     * Returns true if this PhysicalNode is a PhysicalObject.
     */
    public boolean isGeometric(){
        return geometric;
    }
    public void setGeometric(boolean geometric){
        this.geometric = geometric;
    }



    // *************************************************************************************
    // *        INTERACTION WITH PHYSICAL_OBJECTS (secretion, reading concentration etc.)  *
    // *************************************************************************************

    /**
     * Returns the concentration of an extra-cellular Chemical at this PhysicalNode.
     *
     * @param id the name of the substance
     * @return the concentration
     */
    public double getExtracellularConcentration(String id){
        return so_node.getExtracellularConcentration(id);
    }

    /**
     * Returns the concentration of an extra-cellular Chemical at this PhysicalNode.
     *
     * @param id the name of the substance
     * @return the concentration
     */
    public double getSheppardConcentration(String id){
        return so_node.getSheppardConcentration(id);
    }

    /**
     * Returns the concentration of an extra-cellular Chemical outside this PhysicalNode.
     *
     * @param id       the name of the substance
     * @param location the place where concentration is probed
     * @return the concentration
     */
    public double getExtracellularConcentration(String id, double[] location){
        return so_node.getExtracellularConcentration(id, location);
    }

    public void setExtracellularConcentration(String id, double concentration){
        so_node.setExtracellularConcentration(id, concentration);
    }

    /**
     * Returns the gradient at the space node location for a given substance.
     * The way this method is implemented was suggested by Andreas Steimer.
     *
     * @param id the name of the Chemical we have to compute the gradient of.
     * @return [dc/dx, dc/dy, dc/dz]
     */
    public double[] getExtracellularGradient(String id){
        return so_node.getExtracellularGradient(id);
    }

    /**
     * Modifies the quantity (increases or decreases) of an extra-cellular Chemical.
     * If this <code>PhysicalNode</code> already has an <code>Chemical</code> instance
     * corresponding to the type given as argument (with the same id), the fields
     * quantity and concentration in it will be modified, based on a computation depending
     * on the simulation time step and the space volume. If there is no such Chemical
     * instance already, a old instance is requested from World.
     * <p/>
     * This method is not used for diffusion, but only by biological classes...
     *
     * @param id              the name of the Chemical to change.
     * @param rate the rate of quantity production (QUANTITY per UNIT TIME)
     */
    public void modifyExtracellularQuantity(String id, double rate){
        so_node.modifyExtracellularQuantity(id, rate);
    }


    // *************************************************************************************
    // *                            RUN (diffusion, degradation)                           *
    // *************************************************************************************


    // *************************************************************************************
    // *      GETTERS & SETTERS                                                            *
    // *************************************************************************************


    /**
     * Returns the position of the <code>SpatialOrganizationNode</code>.
     * Equivalent to getSoNode().getPosition().
     */
    public double[] getSoNodePosition(){
        return so_node.getPosition();
    }

    /**
     * returns all <code>PhysicalNodes</code> considered as neighbors.
     */
    public Collection<PhysicalNode> getNeighboringPhysicalNodes(){
        return so_node.getNeighbours();
    }
    public synchronized Collection<PhysicalNode> getNeighboringPhysicalNodes(double range){
        return so_node.getNeighbours(range);
    }

    /**
     * Sets the SpatialOrganizationNode (vertex in the triangulation neighboring system).
     */
    public SpaceNodeFacade getSoNode(){
        return so_node;
    }

    /**
     * Returns the SpatialOrganizationNode (vertex in the triangulation neighboring system).
     */
    public void setSoNode(SpaceNodeFacade son){
        this.so_node = son;
    }


    /**
     * All the (diffusible) chemicals that are present in the space defined by this physicalNode.
     */
    public HashT<String, Chemical> getExtracellularChemicals(){
        return so_node.getDiffusionNode().getChemicals();
    }

    public void applyChanges(PhysicalNode node){
    }

    public void removeLocally(){
//				ShowConsoleOutput.println("removing localy node only "+soNode.getId());
        World.getInstance().removePhysicalNode(this);
    }

    public void installLocally(){
        World.getInstance().addPhysicalNode(this);
    }

    public void prefetchDependencies(){
        checkHostDependence();
    }


    public void checkNeighbors(HashT<String, HashT<Long, PhysicalNode>> remotes, String belonging_host){
        for(String host : depending_hosts){
            if(host.equals(belonging_host))
                continue;

            if(!remotes.containsKey(host))
                remotes.put(host, new HashT<Long, PhysicalNode>());

            remotes.get(host).put(so_node.getID(), this);
        }
    }


    public void checkHostDependence(){
        depending_hosts = new ArrayList<>();
        ArrayList<Long> neighbour_keys = so_node.getNeighborKeys();
        int host_t = getHost().hashCode();

        for(long key : neighbour_keys){
            String host = so_node.getNeigbour(key).getHost();
            int t = host.hashCode();

            if(host_t != t)
                if(!depending_hosts.contains(host))
                    depending_hosts.add(host);
        }
    }

    protected String getHost(){
        return getSoNode().getObjectRef().getPartitionId().getHost();
    }

    public void updateDependenciesIgnoreTimestep(){
        DrawSlotGrid.setSpacenode(so_node);
        so_node.updateDependenciesIgnoreTimestep();
        checkHostDependence();
        DrawSlotGrid.setSpacenode(so_node);
    }

    public ArrayList<String> getDependingHosts(){
        return depending_hosts;
    }
    public ArrayList<PhysicalNode> getDependingNodes(){
        return new ArrayList<PhysicalNode>();
    }
    public double getCreationTime(){
        return creation_time;
    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        geometric = is.readBoolean();
        creation_time = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        os.writeBoolean(geometric);
        os.writeDouble(creation_time);
    }
}

