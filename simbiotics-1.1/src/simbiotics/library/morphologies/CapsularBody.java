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
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.core.engine.Constants;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;

import static cx3dp.utilities.Matrix.add;
import static cx3dp.utilities.Matrix.scalarMult;

/**
 * Created by jonny on 25/02/17.
 */
public class CapsularBody implements iBody {
    public Geometry parent_geometry;
    public Geometry second_geometry;
    public PhysicalBond spine_bond;
    public Agent agent;
    public String body_type;
    public double mass;
    public double length;
    private double birth_length = 1.0;


    public CapsularBody(String body_type){
        this.body_type = body_type;
    }
    public double[] getOrientation(){
        return Matrix.normalize(Matrix.subtract(second_geometry.getMassLocation(), parent_geometry.getMassLocation()));
    }

    public iBody getCopy(){
        return new CapsularBody(body_type);
    }

    public void apply(){
        spine_bond.forceRestingLength(length);

        if(!spine_bond.isAlive())
            agent.kill();

        // apply the physics (updated geometry)
        parent_geometry.apply();
        second_geometry.apply();
    }


    public void uninstall(){
        parent_geometry.uninstall();
        second_geometry.uninstall();
    }


    @Override
    public iBody divide(double ratio){

        // calculate the new radii
        double radius = getRadius();

        // calculate the new radii
        double length = getBirthLength();

        // initialise variables for locating cell positions
        World world = World.getInstance();

        double offset = 0;
        double[] displace_1_a = scalarMult(radius + offset, getOrientation());
        double[] displace_1_b = scalarMult(length + radius + offset, getOrientation());
        double[] displace_2_a = scalarMult(-radius - offset, getOrientation());
        double[] displace_2_b = scalarMult(-length - radius - offset, getOrientation());

        // get new positions based on these displacements
        double[] mass_location = getMassLocation();
        double[] position_1_a = add(mass_location, displace_1_a);
        double[] position_1_b = add(mass_location, displace_1_b);
        double[] position_2_a = add(mass_location, displace_2_a);
        double[] position_2_b = add(mass_location, displace_2_b);

        double deviation = 0.01;
        double offset_1 = -deviation + (Math.random() * 2 * deviation);
        double offset_2 = -deviation + (Math.random() * 2 * deviation);
        double offset_3 = -deviation + (Math.random() * 2 * deviation);
        position_1_b = add(position_1_b, new double[]{0.0, 0.0, offset_1});
        position_1_b = add(position_1_b, new double[]{0.0, offset_2, 0.0});
        position_1_b = add(position_1_b, new double[]{offset_3, 0.0, 0.0});

        // check if the new positions are within bounds
        position_1_a = world.positionIntoBounds(position_1_a);
        position_1_b = world.positionIntoBounds(position_1_b);
        position_2_a = world.positionIntoBounds(position_2_a);
        position_2_b = world.positionIntoBounds(position_2_b);

        parent_geometry.setMassLocation(position_1_a);
        second_geometry.setMassLocation(position_1_b);
        parent_geometry.updateSpatialOrganizationNodePosition();
        second_geometry.updateSpatialOrganizationNodePosition();
        spine_bond.forceRestingLength(length);
        setLength(length);
        setDiameter(radius * 2, false);

        // create the new Sphere
        Geometry child_parent_geometry = parent_geometry.getCopy();
        Geometry child_second_geometry = second_geometry.getCopy();
        child_parent_geometry.setBirthDiameter(parent_geometry.getBirthDiameter());
        child_second_geometry.setBirthDiameter(second_geometry.getBirthDiameter());

        CapsularBody capsular = new CapsularBody(body_type);
        capsular.setBirthLength(length);
        capsular.setLength(length);
        capsular.addParentGeometry(child_parent_geometry, position_2_a, false);
        capsular.addChildGeometry(child_second_geometry, position_2_b, child_parent_geometry, false);
        capsular.spine_bond.forceRestingLength(length);
        capsular.setColor(ColourSchemeManager.mutateColour(getColor(), 12));
        capsular.setDensity(getDensity());
        capsular.setDiameter(radius * 2, false);
        capsular.calculateMass();
        child_parent_geometry.updateSpatialOrganizationNodePosition();
        child_second_geometry.updateSpatialOrganizationNodePosition();
        calculateMass();

        return capsular;
    }

    public void installGeometry(Geometry geometry, double[] position){
        if(geometry.getSoNode() == null)
            geometry.setSoNode(World.getInstance().getSpatialOrganizationNodeInstance(position, geometry));
    }
    @Override
    public void addChildGeometry(Geometry child_geometry, double[] position, Geometry parent){
        addChildGeometry(child_geometry, position, parent, true);
    }
    public void addChildGeometry(Geometry child_geometry, double[] position, Geometry parent, boolean install_locally){
        addGeometry(child_geometry, position, install_locally);
        birth_length = length = Matrix.norm(Matrix.subtract(parent.getMassLocation(), child_geometry.getMassLocation()));
        spine_bond = new PhysicalBond(parent, child_geometry, new SpringMechanism(Constants.get("INTERNAL_SPRING_CONSTANT")));
        spine_bond.setBondType("internal_bond");
        spine_bond.setBondGeometry("tubular");
        spine_bond.setExtensionPercentage(1.25);
        spine_bond.setSpringOffset(0);
        spine_bond.forceRestingLength(length);
        parent.applyPhysicalBond(spine_bond);
        child_geometry.applyPhysicalBond(spine_bond);
    }

    @Override
    public void addGeometry(Geometry geometry, double[] position){
        addGeometry(geometry, position, true);
    }

    public void addGeometry(Geometry geometry, double[] position, boolean install_locally){

        if(geometry.getSoNode() == null)
            geometry.setSoNode(World.getInstance().getSpatialOrganizationNodeInstance(position, geometry));

        geometry.install(getAgent(), install_locally);
        geometry.setColor(Color.BLUE);
        second_geometry = geometry;
    }

    public void addParentGeometry(Geometry geometry, double[] position){
        addParentGeometry(geometry, position, true);
    }
    public void addParentGeometry(Geometry geometry, double[] position, boolean install_locally){
        setParentGeometry(geometry);
        addGeometry(geometry, position, install_locally);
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

            ArrayList<Geometry> other_body = bond.getOppositeGeometry(getParentGeometry()).getFullStructure(checked);
            if(other_body == null)
                continue;
            for(Geometry geometry_2 : other_body)
                geometries.add(geometry_2);
        }
        return geometries;
    }

    @Override
    public double[] getMassLocation(){
        double[] parent_location = parent_geometry.getMassLocation();
        double[] second_location = second_geometry.getMassLocation();
        double[] center_location = Matrix.add(second_location, Matrix.scalarMult(length / 2, Matrix.normalize(Matrix.subtract(parent_location, second_location))));
        return center_location;
    }
    public void setMassLocation(double[] mass_location){

    }

    public void setParentGeometry(Geometry geometry){
        this.parent_geometry = geometry;
    }

    public String getBodyType(){
        return body_type;
    }

    public void setSpineLength(double length){
        this.length = length;
    }
    public void setLength(double length){
        this.length = length;
    }
    public void addLength(double length){
        this.length += length;
    }
    public double getLength(){
        return length;
    }

    public double getBirthLength(){
        return birth_length;
    }
    public void setBirthLength(double birth_length){
        this.birth_length = birth_length;
    }

    public double getDensity(){
        return parent_geometry.getDensity();
    }
    public void setDensity(double density){
        this.parent_geometry.density = density;
        this.second_geometry.density = density;
    }
    @Override
    public void setColor(Color colour){
        parent_geometry.setColor(colour);
        second_geometry.setColor(colour);
    }

    @Override
    public Color getColor(){
        return parent_geometry.getColor();
    }

    @Override
    public void addIntracellularChemical(Chemical chemical){
        parent_geometry.addIntracellularChemical(chemical);
        second_geometry.addIntracellularChemical(chemical.getCopy());
    }

    @Override
    public HashT<String, Chemical> getIntracellularChemicals(){
        return parent_geometry.getIntracellularChemicals();
    }

    public void setIntracellularChemicalQuantity(String chemical_id, double quantity){
        parent_geometry.getIntracellularChemicals().get(chemical_id).setQuantity(quantity);
        parent_geometry.getIntracellularChemicals().get(chemical_id).applyCalculations();
        //second_geometry.getIntracellularChemicals().get(chemical_id).setQuantity(quantity/2);
        //second_geometry.getIntracellularChemicals().get(chemical_id).applyCalculations();
    }

    public double getCapMass(){
        return (parent_geometry.getMass()/2) + (second_geometry.getMass()/2);
    }

    public double getCylindricalMass(){
        return getCylindricalVolume() / getDensity();
    }

    public double getCylindricalVolume(){
        return (Math.PI * Math.pow(getRadius(), 2)) * length;
    }

    public void calculateMass(){
        setMass(getVolume() * getDensity(), false);
    }
    @Override
    public void changeMassByAmount(double delta_mass){
        setMass(getMass() + delta_mass);
    }

    public void updateLengthFromMass(double target_mass){
        setLengthByTargetVolume(target_mass / getDensity());
    }

    public void setLengthByTargetVolume(double volume){
        this.length = (volume / (Math.PI * Math.pow(getRadius(), 2))) - ((4/3) * getRadius());
    }

    public void setBirthLengthByTargetVolume(double volume){
        //V = πr^2((4/3)r + a)
        this.birth_length = (volume / (Math.PI * Math.pow(getRadius(), 2))) * ((4/3) * getRadius());
    }

    @Override
    public void setMass(double mass, boolean update_diameter){
        setMass(mass);
    }
    @Override
    public void setMass(double mass){
        this.mass = mass;
        parent_geometry.setMass(mass/2, false);
        second_geometry.setMass(mass/2, false);
        updateLengthFromMass(getMass());
    }
    public double getMass(){
        return mass;
    }
    @Override
    public double getVolume(){
        return (Math.PI * Math.pow(getRadius(), 2)) * (((4/3)*getRadius()) + getLength());
    }

    public double getSurfaceArea(){
        return 2 * Math.PI * getRadius() * (2 * getRadius() + getLength());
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

    public ArrayList<Geometry> getContactingGeometries(){
        ArrayList<Geometry> contacting_geometries = new ArrayList<>();
        for(Geometry g : getFullBody())
            contacting_geometries.addAll(g.getContactingGeometries());
        return contacting_geometries;
    }

    @Override
    public void installLocally(){
        parent_geometry.installLocally();
        second_geometry.installLocally();
    }

    public void setMassByTargetVolume(double volume){
        setMass(volume * getDensity());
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
        second_geometry.setDiameter(diameter);
    }

    @Override
    public void setDiameter(double diameter, boolean update_mass){
        parent_geometry.setDiameter(diameter, update_mass);
        second_geometry.setDiameter(diameter, update_mass);
    }

    @Override
    public double getDiameter(){
        return parent_geometry.getDiameter();
    }

    @Override
    public void changeDiameter(double diameter){
        parent_geometry.changeDiameter(diameter);
        second_geometry.changeDiameter(diameter);
    }

    @Override
    public double getRadius(){
        return parent_geometry.getRadius();
    }

    @Override
    public void setPressure(double pressure){
        parent_geometry.setPressure(pressure / 2);
        second_geometry.setPressure(pressure / 2);
    }

    @Override
    public void addPressure(double pressure){
        parent_geometry.addPressure(pressure / 2);
        second_geometry.addPressure(pressure / 2);
    }

    @Override
    public double getPressure(){
        return parent_geometry.getPressure() + second_geometry.getPressure();
    }

    @Override
    public void applyForce(double[] force){
        parent_geometry.applyForce(force);
        second_geometry.applyForce(force);
    }

    @Override
    public Agent getAgent(){
        return agent;
    }

    @Override
    public void setAgent(Agent agent){
        this.agent = agent;
        if(parent_geometry != null)
            parent_geometry.setAgent(agent);
        if(second_geometry != null)
            second_geometry.setAgent(agent);
    }

    @Override
    public double getExtracellularConcentration(String chemical_id){
        return (parent_geometry.getExtracellularConcentration(chemical_id) + second_geometry.getExtracellularConcentration(chemical_id))/2;
    }

    @Override
    public void modifyExtracellularQuantity(String chemical_id, double rate){
        parent_geometry.modifyExtracellularQuantity(chemical_id, rate / 2);
        second_geometry.modifyExtracellularQuantity(chemical_id, rate / 2);
    }
    @Override
    public void modifyIntracellularQuantity(String chemical_id, double rate){
        parent_geometry.modifyIntracellularQuantity(chemical_id, rate / 2);
        second_geometry.modifyIntracellularQuantity(chemical_id, rate / 2);
    }
    @Override
    public void setVelocity(double[] velocity){
        parent_geometry.setVelocity(velocity);
        second_geometry.setVelocity(velocity);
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
        ArrayList<PhysicalBond> bonds = getParentGeometry().getPhysicalBonds();
        bonds.addAll(second_geometry.getPhysicalBonds());
        return bonds;
    }

    @Override
    public void setDirection(double[] direction){
        parent_geometry.setDirection(direction);
        second_geometry.setDirection(direction);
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
        return (parent_geometry.getSheppardConcentration(chemical_id) + second_geometry.getSheppardConcentration(chemical_id))/2;
    }

    @Override
    public HashMap<String, Chemical> getExtracellularChemicals(){
        return parent_geometry.getExtracellularChemicals();
    }

    @Override
    public double getIntracellularConcentration(String chemical_id){
        return parent_geometry.getIntracellularConcentration(chemical_id);
    }

    @Override
    public Long getId(){
        return parent_geometry.getId();
    }

    @Override
    public void addForceImmunity(String force_id){
        parent_geometry.addForceImmunity(force_id);
        second_geometry.addForceImmunity(force_id);
    }

    @Override
    public void setAdherence(double adherence){
        parent_geometry.setAdherence(adherence);
        second_geometry.setAdherence(adherence);
    }

    public void rotate(double[] rotation){
        // x′ = (  (x - cx) * cos(θ) + (y - cy) * sin(θ) ) + cx
        // y′ = ( -(x - cx) * sin(θ) + (y - cy) * cos(θ) ) + cy

        double[] pos1 = parent_geometry.getMassLocation();
        double[] pos2 = second_geometry.getMassLocation();
        double[] center = getMassLocation();
        double theta = Math.random() * 360;
        pos1 = rotatePoint(pos1, theta, center);
        pos2 = rotatePoint(pos2, theta, center);

        parent_geometry.setMassLocation(pos1);
        second_geometry.setMassLocation(pos2);
        parent_geometry.updateSpatialOrganizationNodePosition();
        second_geometry.updateSpatialOrganizationNodePosition();

    }

    public double[] rotatePoint(double[] point, double theta, double[] center){
        double[] new_point = new double[]{point[0], point[1], point[2]};
        new_point[0] = ((point[0] - center[0]) * Math.cos(theta) + (point[2] - center[2]) * Math.sin(theta)) + center[0];
        new_point[2] = (-(point[0] - center[0]) * Math.sin(theta) + (point[2] - center[2]) * Math.cos(theta)) + center[2];
        return new_point;
    }


}
