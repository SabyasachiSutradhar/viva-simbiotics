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

package simbiotics.library.agents;

import simbiotics.core.objects.PhysicalBond;
import simbiotics.core.objects.Adherence;
import simbiotics.plugs.interfaces.iBody;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.morphologies.SphericalBody;
import simbiotics.core.engine.Constants;
import simbiotics.plugs.base.Agent;
import simbiotics.plugs.base.Geometry;
import simbiotics.library.geometry.Sphere;
import simbiotics.core.model.World;

import java.awt.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 09/07/15.
 */
public class EPSParticle extends Agent {
    protected Geometry geometry;
    protected static double birth_diameter;
    protected double adherence;
    protected boolean forms_bonds;

    /** Constructors **/
    public EPSParticle(){
        super(World.getInstance().getAgentCounter().incrementAndGet(), "eps");
        this.forms_bonds = true;
        birth_diameter = Constants.get("EPS_DEFAULT_DIAMETER");;
    }

    public EPSParticle(double adherence){
        super(World.getInstance().getAgentCounter().incrementAndGet(), "eps");
        this.adherence = adherence;
        this.forms_bonds = true;
        birth_diameter = Constants.get("EPS_DEFAULT_DIAMETER");;
    }
    public EPSParticle getCopy(){
        EPSParticle eps = new EPSParticle(adherence);
        eps.forms_bonds = forms_bonds;
        return eps;
    }

    @Override
    public void run(){
       if(forms_bonds)
           adhere();
    }

    public void apply(){
        getGeometry().apply();
    }

    public void kill(){
                    // DO THIS
    }

    public void adhere(){

        Geometry geometry = getGeometry();

        // step through all physical objects that this is in contact with
        for(Geometry other_geometry: geometry.getContactingGeometries()){

            // don't compare geometries twice (only the one with the smaller id checks)
            if(geometry.getId() > other_geometry.getId()) continue;

            // exit if there is already a bond with this physical object
            if(geometry.haveIBondedWith(other_geometry)) continue;

            if(other_geometry.getAgent().getType().equals("eps")){
                PhysicalBond bond = new PhysicalBond(geometry, other_geometry, new SpringMechanism(Constants.get("EPS_TO_EPS_SPRING_CONSTANT")));
                bond.setBondType("cell_eps");
                geometry.addPhysicalBond(bond);
                other_geometry.addPhysicalBond(bond);
                continue;
            }
        }
    }

    /** Generate a standard EPS particle **/
    public static EPSParticle generateStandardEPS(double[] position, boolean forms_bonds){
        EPSParticle eps = new EPSParticle();
        iBody body = new SphericalBody("singular");
        eps.installBody(body);
        eps.forms_bonds = forms_bonds;
        body.addParentGeometry(new Sphere(birth_diameter, new Color(136, 220, 98, 150)), position);
        return eps;
    }

    /**
     * Generate a sticky EPS particle
     **/
    public static EPSParticle generateStickyEPS(double[] position, Adherence adherence){
        return generateStickyEPS(position, adherence.getValue());
    }
    public static EPSParticle generateStickyEPS(double[] position, double adherence){
        EPSParticle eps = new EPSParticle();
        iBody body = new SphericalBody("singular");
        eps.installBody(body);
        body.addParentGeometry(new Sphere(birth_diameter, new Color(93, 220, 140, 50)), position);
        eps.getBody().setDiameter(birth_diameter);
        eps.getBody().setMass(0.5, false);
        eps.getBody().addForceImmunity("brownian");
        eps.getBody().addForceImmunity("paper_displacement");
        eps.getBody().setAdherence(adherence);
        return eps;
    }

    /** Install a geometry to this EPS particle **/
    public void installBody(Geometry new_geometry, double[] position){

        // Create a old SpatialOrganisaitonNode for the geometry if it does not have one
        if(new_geometry.getSoNode() == null)
            new_geometry.setSoNode(World.getInstance().getSpatialOrganizationNodeInstance(position, new_geometry));

        // Remove any currently installed geometry from the simulation
        if(geometry != null)
            geometry.uninstall();

        // Set the old geometry and install it
        geometry = new_geometry;
        geometry.install(this);
    }

    /** Getters and setters **/
   /* public Geometry getGeometry() {
        return geometry;
    }*/
    public static double getBirthRadius() {
        return birth_diameter / 2;
    }

    /** Serialization **/
    @Override
    public void serialize(DataOutputStream os) throws IOException {

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException {

    }
}
