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

package simbiotics.library.morphologies;

import cx3dp.spacialOrganisation.SpaceNodeFacade;
import cx3dp.spacialOrganisation.SpatialOrganizationNode;
import cx3dp.utilities.HashT;
import cx3dp.utilities.Matrix;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.plugs.interfaces.iBody;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.base.Agent;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;

/**
 * Created by jonny on 25/02/17.
 */
public class ChainedBody implements iBody {
    public ArrayList<Geometry> geometries;
    public Geometry parent_geometry;
    public Agent agent;
    public String body_type;

    public ChainedBody(String body_type){
        this.body_type = body_type;
    }

    public void apply(){
        for(Geometry geometry : getFullBody())
            geometry.apply();
    }

    @Override
    public iBody getCopy(){
        return new ChainedBody(body_type);
    }

    @Override
    public iBody divide(double ratio){
        iBody new_body = getCopy();
        /////////////////////////////////// FIX!!! new_body.addGe(parent_geometry.divide(ratio));
        return new_body;
    }
    @Override
    public void uninstall(){
        for(Geometry geometry : geometries)
            geometry.uninstall();
    }

    @Override
    public double[] getMassLocation(){
        return parent_geometry.getMassLocation();
    }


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
        geometries.add(getParentGeometry());

        // loop through all bond partners, recursively add all geometries with the same agent id
        ArrayList<PhysicalBond> bonds = getPhysicalBonds();
        for(PhysicalBond bond : bonds){
            if(bond == null)
                continue;

            Geometry other_geometry = bond.getOppositeGeometry(getParentGeometry());
            if(other_geometry == null)
                continue;

            Agent agent = other_geometry.getAgent();
            if(agent.getID() == getAgent().getID()){
                ArrayList<Geometry> other_body = bond.getOppositeGeometry(getParentGeometry()).getFullBody(checked);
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
        geometries.add(getParentGeometry());

        // loop through all bond partners, recursively add all geometries with the same agent id
        ArrayList<PhysicalBond> bonds = getPhysicalBonds();
        for(PhysicalBond bond : bonds){
            if(bond == null)
                continue;

            Geometry other_geometry = bond.getOppositeGeometry(getParentGeometry());
            if(other_geometry == null)
                continue;

            Agent agent = other_geometry.getAgent();
            ArrayList<Geometry> other_body = bond.getOppositeGeometry(getParentGeometry()).getFullStructure(checked);
            if(other_body == null)
                continue;
            for(Geometry geometry_2 : other_body)
                geometries.add(geometry_2);
        }
        return geometries;
    }

    public double getSurfaceArea(){
        return 0;
    }

    @Override
    public void setColor(Color colour){
        parent_geometry.setColor(colour);
    }

    @Override
    public Color getColor(){
        return parent_geometry.getColor();
    }

    @Override
    public void addIntracellularChemical(Chemical chemical){
        parent_geometry.addIntracellularChemical(chemical);
    }

    @Override
    public HashT<String, Chemical> getIntracellularChemicals(){
        return parent_geometry.getIntracellularChemicals();
    }

    public void setIntracellularChemicalQuantity(String chemical_id, double quantity){
        parent_geometry.getIntracellularChemicals().get(chemical_id).setQuantity(quantity);
        parent_geometry.getIntracellularChemicals().get(chemical_id).applyCalculations();
    }

    @Override
    public double getMass(){
        return parent_geometry.getMass();
    }

    @Override
    public void changeMassByAmount(double delta_mass){
        parent_geometry.changeMassByAmount(delta_mass);
    }

    @Override
    public void setMass(double mass, boolean update_diameter){
        parent_geometry.setMass(mass, update_diameter);
    }

    @Override
    public void setMass(double mass){
        parent_geometry.setMass(mass);
    }

    @Override
    public double getVolume(){
        return parent_geometry.getVolume();
    }



    @Override
    public SpatialOrganizationNode getSoNode(){
        return parent_geometry.getSoNode();
    }

    @Override
    public void setSoNode(SpaceNodeFacade son){
        parent_geometry.setSoNode(son);
    }

    @Override
    public void installGeometries(iBody new_body, double[] position){

    }

    @Override
    public void installLocally(){
        parent_geometry.installLocally();
    }

    public double getDensity(){
        return parent_geometry.getDensity();
    }

    @Override
    public void setBirthDiameter(double birth_diameter){
        parent_geometry.setBirthDiameter(birth_diameter);
    }

    @Override
    public double getBirthDiameter(){
        return parent_geometry.getBirthDiameter();
    }

    @Override
    public void setDiameter(double diameter){
        parent_geometry.setDiameter(diameter);
    }

    @Override
    public void setDiameter(double diameter, boolean update_mass){
        parent_geometry.setDiameter(diameter, update_mass);
    }

    @Override
    public double getDiameter(){
        return parent_geometry.getDiameter();
    }

    @Override
    public void changeDiameter(double diameter){
        parent_geometry.changeDiameter(diameter);
    }

    @Override
    public double getRadius(){
        return parent_geometry.getRadius();
    }

    @Override
    public void setPressure(double pressure){
        parent_geometry.setPressure(pressure);
    }

    @Override
    public void addPressure(double pressure){
        parent_geometry.addPressure(pressure);
    }

    @Override
    public double getPressure(){
        return parent_geometry.getPressure();
    }

    @Override
    public void applyForce(double[] force){
        parent_geometry.applyForce(force);
    }

    @Override
    public Agent getAgent(){
        return agent;
    }

    @Override
    public void setAgent(Agent agent){
        this.agent = agent;
        if(geometries != null)
            for(Geometry geometry : geometries)
                geometry.setAgent(agent);
    }

    @Override
    public double getExtracellularConcentration(String chemical_id){
        return parent_geometry.getExtracellularConcentration(chemical_id);
    }

    @Override
    public void modifyExtracellularQuantity(String chemical_id, double rate){
        parent_geometry.modifyExtracellularQuantity(chemical_id, rate);
    }

    @Override
    public void modifyIntracellularQuantity(String chemical_id, double rate){
        parent_geometry.modifyIntracellularQuantity(chemical_id, rate);
    }
    @Override
    public void setVelocity(double[] velocity){
        parent_geometry.setVelocity(velocity);
    }

    @Override
    public Geometry getParentGeometry(){
        return parent_geometry;
    }

    @Override
    public Collection<PhysicalNode> getNeighboringPhysicalNodes(){
        return parent_geometry.getNeighboringPhysicalNodes();
    }
    @Override
    public Collection<PhysicalNode> getNeighboringPhysicalNodes(double range){
        return parent_geometry.getNeighboringPhysicalNodes(range);
    }

    @Override
    public ArrayList<PhysicalBond> getPhysicalBonds(){
        return getParentGeometry().getPhysicalBonds();
    }

    @Override
    public void setDirection(double[] direction){
        parent_geometry.setDirection(direction);
    }


    @Override
    public double[] getVelocity(){
        return parent_geometry.getVelocity();
    }

    @Override
    public int[] getWrapped(){
        return parent_geometry.getWrapped();
    }

    @Override
    public double getSheppardConcentration(String chemical_id){
        return parent_geometry.getSheppardConcentration(chemical_id);
    }

    @Override
    public HashMap<String, Chemical> getExtracellularChemicals(){
        return parent_geometry.getExtracellularChemicals();
    }

    @Override
    public double getIntracellularConcentration(String chemical_id){
        return parent_geometry.getIntracellularConcentration(chemical_id);
    }
    public ArrayList<Geometry> getContactingGeometries(){
        ArrayList<Geometry> contacting_geometries = new ArrayList<>();
        for(Geometry g : getFullBody())
            contacting_geometries.addAll(g.getContactingGeometries());
        return contacting_geometries;
    }

    @Override
    public Long getId(){
        return parent_geometry.getId();
    }

    @Override
    public void addForceImmunity(String force_id){
        parent_geometry.addForceImmunity(force_id);
    }

    @Override
    public void setAdherence(double adherence){
        parent_geometry.setAdherence(adherence);
    }



    public void installGeometry(Geometry geometry, double[] position){
        if(geometry.getSoNode() == null)
            geometry.setSoNode(World.getInstance().getSpatialOrganizationNodeInstance(position, geometry));
    }
    @Override
    public void addChildGeometry(Geometry child_geometry, double[] position, Geometry parent){
        installChildGeometry(child_geometry, position, parent, "segmented");
    }
    public void installChildGeometry(Geometry child_geometry, double[] position, Geometry parent, String body_type){

        addGeometry(child_geometry, position);

        PhysicalBond bond = new PhysicalBond(parent, child_geometry, new SpringMechanism(Constants.get("INTERNAL_SPRING_CONSTANT")));
        bond.setBondType("internal_bond");
        bond.bond_geometry = body_type;
        bond.setSpringOffset(Matrix.norm(Matrix.subtract(parent.getMassLocation(), child_geometry.getMassLocation())) - parent.getRadius() - child_geometry.getRadius());
        bond.setExtensionPercentage(99999);
        parent.applyPhysicalBond(bond);
        child_geometry.applyPhysicalBond(bond);
    }

    @Override
    public void addGeometry(Geometry geometry, double[] position){
        if(geometries == null)
            geometries = new ArrayList<>();

        if(geometry.getSoNode() == null)
            geometry.setSoNode(World.getInstance().getSpatialOrganizationNodeInstance(position, geometry));

        geometry.install(getAgent());

        geometries.add(geometry);
    }

    public void addParentGeometry(Geometry geometry, double[] position){
        setParentGeometry(geometry);
        addGeometry(geometry, position);
    }

    public void setParentGeometry(Geometry geometry){
        this.parent_geometry = geometry;
    }

    public String getBodyType(){
        return body_type;
    }

    public void rotate(double[] rotation){

    }
}
