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

package simbiotics.library.models.dna_hydrogel.util;

import cx3dp.utilities.Matrix;
import simbiotics.core.objects.BindingSite;
import simbiotics.library.agents.Cell;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iInteraction;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.general.CellularProperties;
import simbiotics.utils.json.JSONArray;
import simbiotics.utils.json.JSONObject;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 23/09/15.
 */
public class DNAHybridisation extends Behaviour {

    // probably of an adhesion event
    private double time_step;

    // max surface bonds
    public double local_factor = 1;

    // list of linking sites we have
    private ArrayList<BindingSite> sites;

    public boolean hasHybridised(){
        return n > 0;
    }

    /** Constructors and copy **/
    public DNAHybridisation(){
        this.behaviour_type = "dna_hybridisation";
        this.sites = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
    }
    public DNAHybridisation(String... sites){
        this.behaviour_type = "dna_hybridisation";
        this.sites = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
        for(String site_id: sites)
            this.sites.add(World.getInstance().bindingSiteInstance(site_id));
    }
    public DNAHybridisation(BindingSite... sites){
        this.behaviour_type = "dna_hybridisation";
        this.sites = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
        for(BindingSite s: sites) this.sites.add(s);
    }
    public DNAHybridisation(ArrayList<BindingSite> sites){
        this.behaviour_type = "dna_hybridisation";
        this.sites = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
        for(BindingSite site : sites)
            this.sites.add(site);
    }
    public iBehaviour getCopy(){
        DNAHybridisation adhesion = new DNAHybridisation(new ArrayList<>((ArrayList<BindingSite>)sites.clone()));
        adhesion.setBehaviourId(behaviour_id);
        adhesion.setBehaviourType(behaviour_type);
        return adhesion;
    }

    /** Apply the changes synchronously at each timestep (run is called on all modules, then apply) **/
    @Override
    public void apply(){

    }

    /** Run the module at each iteration **/
    public void run(){
        if(n > 1){
            System.out.println("DNAHybridisation.run() : Error! This strand has more than 1 hybridisation");
            for(PhysicalBond bond : agent.getGeometry().getPhysicalBonds())
                if(bond.getBondType().equals("hybridisation"))
                    for(int m = 0; m < n; m++){
                        if(Math.random() > (1 / n)){
                            bond.destroy();
                            break;
                        }
                        if(m == n - 1)
                            bond.destroy();
                    }
        } if(n < 0){
            n = 0;
        }
        for(Geometry geometry : agent.getFullBody())
            checkForHybridisation(geometry);
    }

    public void checkForHybridisation(Geometry geometry){

        if(hasHybridised())
            return;

        // step through all physical objects that this is in contact with
        for(Geometry other_geometry: geometry.getContactingGeometries()){

            // ensure this is only calculated once per pair
            if(geometry.getId() > other_geometry.getId())
                continue;

            // check if the other geometry belongs to the same agent, and if so whether they can bond
            if(geometry.getAgent().getID() == other_geometry.getAgent().getID())
                continue;

            // check if the other geometry belongs to the same body, and if so whether they can bond
            if(geometry.inSameStructureAs(other_geometry))
                continue;

            // skip if already formed a bond
            if(geometry.haveIBondedWith(other_geometry))
                continue;

            // EPS bonding
            if(other_geometry.getAgent().getType().equals("eps")){
                PhysicalBond new_bond = new PhysicalBond(geometry, other_geometry, new SpringMechanism(Constants.get("EPS_TO_CELL_SPRING_CONSTANT")));
                geometry.addPhysicalBond(new_bond);
                other_geometry.addPhysicalBond(new_bond);
                continue;
            }

            // check the geometry is a cell
            if(!other_geometry.getAgent().getType().equals("cell"))
                continue;

            // get the sites of the opposing physical object
            DNAHybridisation other_aggregation = other_geometry.<Cell> getAgentCasted().getCellModuleByKeyCasted(behaviour_type);
            if(other_aggregation == null)
                continue;
            if(other_aggregation.hasHybridised())
                continue;

            ArrayList<BindingSite> other_sites = other_aggregation.getSites();

            // check if linking site is one of the targets and store the interaction which could occur
            iInteraction interaction = null;
            for(BindingSite this_site: getSites())
                for(BindingSite other_site: other_sites)
                    if((interaction = World.getInstance().getInteraction(this_site, other_site)) != null)
                        break;

            // exit a target was found form bond
            if(interaction == null)
                return;

            //local_factor = calculateP(geometry, other_geometry);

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
            PhysicalBond new_bond = new PhysicalBond(geometry, other_geometry, interaction.getInteractionMechanism());
            new_bond.bond_type = "hybridisation";
            geometry.addPhysicalBond(new_bond);
            other_geometry.addPhysicalBond(new_bond);
            hybridise();
            other_aggregation.hybridise();
            continue;
        }
    }

    Object lock = new Object();
    int n = 0;
    public void hybridise(){
        System.out.println("Hybridised [n="+n+"] (should only ever be n=0)");
        synchronized(lock){
            if(n > 0)
                return;
            n++;
        }
    }

    public void displace(){
        System.out.println("Displaced [n="+n+"] (should only ever be n=1)");
        synchronized(lock){
            n--;
        }
    }

    public double calculateP(Geometry geometry, Geometry other_geometry){
        double[] u_a = null;
        double[] u_b = null;
        double[] v_a = null;
        double[] v_b = null;

        for(PhysicalBond bond : geometry.getPhysicalBonds()){
            if(!bond.getBondType().equals("internal_bond"))
                continue;
            u_a = geometry.getMassLocation();
            u_b = bond.getOppositeGeometry(geometry).getMassLocation();
            break;
        }

        for(PhysicalBond bond : other_geometry.getPhysicalBonds()){
            if(!bond.getBondType().equals("internal_bond"))
                continue;
            v_a = other_geometry.getMassLocation();
            v_b = bond.getOppositeGeometry(other_geometry).getMassLocation();
            break;
        }

        if(u_a == null || u_b == null || v_a == null || v_b == null)
            return 0;

        return calculateP(u_a, u_b, v_a, v_b);
    }

    public double calculateP(double[] u_a, double[] u_b, double[] v_a, double[] v_b){
        double[] u = Matrix.subtract(u_a, u_b);
        double[] v = Matrix.subtract(v_a, v_b);
        double udotv = Matrix.dot(u, v);
        return 1- (0.5 * (udotv + 1));
    }

    public static void main(String[] args){
        double[] u_a = new double[]{0.0, 0.0, 0.0};
        double[] u_b = new double[]{-0.0, 0.0, 1.0};
        double[] v_a = new double[]{1.0, 0.0, 0.0};
        double[] v_b = new double[]{2.0, 0.0, 0.0};
        System.out.println(new DNAHybridisation().calculateP(u_a, u_b, v_a, v_b));
    }
    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject module_data){
        JSONArray sites_array = module_data.getJSONArray("sites");
        for(int i = 0; i < sites_array.length(); i++)
            sites.add(World.getInstance().bindingSiteInstance(sites_array.getJSONObject(i).getString("site_"+(i+1))));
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

        // deserialize Sites
        int sites_size = is.readInt();
        for(int i = 0; i < sites_size; i++)
            sites.add(World.getInstance().bindingSiteInstance(is.readUTF()));
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {

        // serialize Module
        super.serialize(os);

        // serialize sites
        os.writeInt(sites.size());
        for(BindingSite site : sites)
            os.writeUTF(site.getSiteId());
    }
}
