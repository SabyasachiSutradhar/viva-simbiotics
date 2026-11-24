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

package simbiotics.library.behaviour.aggregation;

import simbiotics.core.objects.BindingSite;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Behaviour;
import simbiotics.library.agents.Cell;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iInteraction;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.general.CellularProperties;
import simbiotics.core.engine.Constants;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Random;

/**
 * Created by jonny on 23/09/15.
 */
public class CellAdhesion extends Behaviour {

    // probably of an adhesion event
    private double time_step;

    // max surface bonds
    public int max_surface_bonds = 3;
    public int max_cell_bonds = 10;
    protected int surface_bonds = 0;
    protected int cell_bonds = 0;
    public double local_factor = 1;

    public boolean can_bond_to_self = false;

    // list of linking sites we have
    public ArrayList<BindingSite> sites;

    /** Constructors and copy **/
    public CellAdhesion(){
        this.behaviour_type = "cell_adhesion";
        this.sites = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
    }
    public CellAdhesion(String... sites){
        this.behaviour_type = "cell_adhesion";
        this.sites = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
        for(String site_id: sites)
            this.sites.add(World.getInstance().bindingSiteInstance(site_id));
    }
    public CellAdhesion(BindingSite... sites){
        this.behaviour_type = "cell_adhesion";
        this.sites = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
        for(BindingSite s: sites) this.sites.add(s);
    }
    public CellAdhesion(ArrayList<BindingSite> sites){
        this.behaviour_type = "cell_adhesion";
        this.sites = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
        for(BindingSite site : sites)
            this.sites.add(site.getCopy());
    }
    public iBehaviour getCopy(){
        CellAdhesion adhesion = new CellAdhesion(new ArrayList<>((ArrayList<BindingSite>)sites.clone()));
        adhesion.setBehaviourId(behaviour_id);
        adhesion.setBehaviourType(behaviour_type);
        adhesion.active = active;
        adhesion.inheritance_probability = inheritance_probability;
        adhesion.max_surface_bonds = max_surface_bonds;
        adhesion.max_cell_bonds = max_cell_bonds;
        adhesion.can_bond_to_self = can_bond_to_self;
        return adhesion;
    }

    /** Apply the changes synchronously at each timestep (run is called on all modules, then apply) **/
    @Override
    public void apply(){

    }

    /** Run the module at each iteration **/
    public void run(){
        for(Geometry geometry : agent.getFullBody()){
            surfaceAdhesion(geometry);
            cellAdhesion(geometry);
        }
    }

    public void surfaceAdhesion(Geometry geometry){

        if(surface_bonds >= max_surface_bonds)
            return;

        if(!geometry.collidedWithBoundary())
            return;

        BoundaryData boundary_data = geometry.getBoundaryData();
        Object structures = boundary_data.getProperty("structures");
        String[] other_sites;
        if(structures instanceof String){
            other_sites = ((String)structures).split(" AND ");
        }else{
            other_sites = (String[]) structures;
        }

        if(other_sites == null)
            return;

        // check if linking site is one of the targets and store the interaction which could occur
        iInteraction interaction = null;
        shuffle(other_sites);

        for(String other_site: other_sites){
            for(BindingSite this_site : getSites())
                if((interaction = World.getInstance().getInteraction(this_site, other_site)) != null)
                    break;

            // exit a target was found form bond
            if(interaction == null)
                break;

            if(Math.random() > (interaction.getInteractionMechanism().getRate() * time_step))
                break;

            // create the new cell-cell bond
            PhysicalBond new_bond = new PhysicalBond(geometry, (double[]) boundary_data.getProperty("surface_contact_point"), interaction.getInteractionMechanism(), interaction.getInteractionId());
            surfaceBondFormed();
            geometry.addPhysicalBond(new_bond);
        }
    }

    private static void shuffle(String[] array)
    {
        int index;
        String temp;
        Random random = new Random();
        for (int i = array.length - 1; i > 0; i--)
        {
            index = random.nextInt(i + 1);
            temp = array[index];
            array[index] = array[i];
            array[i] = temp;
        }
    }

    public boolean hasMaxCellBonds(){
        return cell_bonds >= max_cell_bonds - surface_bonds;
    }

    public void cellAdhesion(Geometry geometry){

        if(hasMaxCellBonds())
            return;

        // step through all physical objects that this is in contact with
        for(Geometry other_geometry: geometry.getContactingGeometries()){

            // ensure this is only calculated once per pair
            if(geometry.getId() > other_geometry.getId())
                continue;

            // check if the other geometry belongs to the same agent, and if so whether they can bond
            if(geometry.getAgent().getID() == other_geometry.getAgent().getID())
                if(!can_bond_to_self)
                    continue;

            // check if the other geometry belongs to the same body, and if so whether they can bond
            if(geometry.inSameStructureAs(other_geometry))
                if(!can_bond_to_self)
                    continue;

            // skip if already formed a bond
            if(geometry.haveIBondedWith(other_geometry))
                continue;

            // EPS bonding
            if(other_geometry.getAgent().getType().equals("eps")){
                PhysicalBond new_bond = new PhysicalBond(geometry, other_geometry, new SpringMechanism(Constants.get("EPS_TO_CELL_SPRING_CONSTANT")));
                new_bond.setBondType("cell_eps");
                geometry.addPhysicalBond(new_bond);
                other_geometry.addPhysicalBond(new_bond);
                continue;
            }

            // check the geometry is a cell
            if(!other_geometry.getAgent().getType().equals("cell"))
                continue;

            // get the sites of the opposing physical object
            CellAdhesion other_aggregation = other_geometry.<Cell> getAgentCasted().getCellModuleByKeyCasted(behaviour_type);
            if(other_aggregation == null)
                continue;
            if(other_aggregation.hasMaxCellBonds())
                continue;

            ArrayList<BindingSite> other_sites = other_aggregation.getSites();

            // check if linking site is one of the targets and store the interaction which could occur
            iInteraction interaction = null;
            for(BindingSite this_site: getSites())
                for(BindingSite other_site : other_sites)
                    if((interaction = World.getInstance().getInteraction(this_site, other_site)) != null)
                        break;

            // exit a target was found form bond
            if(interaction == null)
                return;

            if(Math.random() > (local_factor * interaction.getInteractionMechanism().getRate() * time_step))
                continue;

            if(agent.getAgentType().equals("e")){
                CellularProperties property_holder = agent.getCellModuleCasted("property_holder");
                CellularProperties other_property_holder = ((iAgent)other_geometry.getAgent()).getCellModuleCasted("property_holder");
                double[] position = ((Geometry)property_holder.getProperty("branch_id")).getAgent().getPosition();
                double[] other_position = ((Geometry)other_property_holder.getProperty("branch_id")).getAgent().getPosition();

                if(Maths.areEquivalent(position, other_position))
                    continue;
            }

            // create the new cell-cell bond
            PhysicalBond new_bond = new PhysicalBond(geometry, other_geometry, interaction.getInteractionMechanism(), interaction.getInteractionId());
            geometry.addPhysicalBond(new_bond);
            other_geometry.addPhysicalBond(new_bond);
            cellBondFormed();
            other_aggregation.cellBondFormed();
            continue;
        }
    }

    /** Surface bonds **/
    public void surfaceBondFormed(){
        surface_bonds++;
    }
    public void surfaceBondBroken(){
        surface_bonds--;
    }
    public void cellBondFormed(){
        cell_bonds++;
    }
    public void cellBondBroken(){
        cell_bonds--;
    }
    public boolean bondedWithSurface(){
        return surface_bonds > 0;
    }

    /** Get the linking sites **/
    public ArrayList<BindingSite> getSites(){
        return sites;
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{

        // deserialize Module
        super.deserialize(is);

        // deserialize this CellAdhesion module
        surface_bonds = is.readInt();
        max_surface_bonds = is.readInt();

        // deserialize Sites
        int sites_size = is.readInt();
        for(int i = 0; i < sites_size; i++)
            sites.add(World.getInstance().bindingSiteInstance(is.readUTF()));
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {

        // serialize Module
        super.serialize(os);

        // serialize this CellAdhesion module
        os.writeInt(surface_bonds);
        os.writeInt(max_surface_bonds);

        // serialize sites
        os.writeInt(sites.size());
        for(BindingSite site : sites)
            os.writeUTF(site.getSiteId());
    }
}
