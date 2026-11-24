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

import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Agent;
import simbiotics.core.model.World;
import simbiotics.library.geometry.Sphere;
import simbiotics.core.engine.Constants;

import java.awt.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 09/07/15.
 */
public class SoluteParticle extends Agent {
    protected Geometry geometry;
    protected static double birth_diameter = Constants.get("SOLUTE_DEFAULT_DIAMETER");
    protected double adherence;

    /** Constructors **/
    public SoluteParticle(){
        super(World.getInstance().getAgentCounter().incrementAndGet(), "solute");
    }

    public SoluteParticle(double adherence){
        super(World.getInstance().getAgentCounter().incrementAndGet(), "solute");
        this.adherence = adherence;
    }
    public SoluteParticle getCopy(){
        SoluteParticle eps = new SoluteParticle(adherence);
        return eps;
    }

    @Override
    public void run(){

    }

    public void apply(){
        geometry.apply();
    }

    public void kill(){

    }

    /**
     * Generate a SoluteParticle at a given position in space with a given adherence value
     *
     * @param position  The position where to create the solute particle
     * @param adherence The adherence property of the solute particle
     * @return  The new solute particle instance
     */
    public static SoluteParticle generateSolute(double[] position, double adherence){

        // create an instance of the solute particle
        SoluteParticle solute = new SoluteParticle();

        // create a geometry instance to represent the solute particle in physical space
        Geometry geometry = new Sphere(birth_diameter, new Color(93, 220, 140, 80));
        geometry.setDiameter(birth_diameter);
        geometry.setAdherence(adherence);

        // install the geometry into the solute particle at the generated position
        solute.installBody(geometry, position);
        return solute;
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
    public Geometry getGeometry() {
        return geometry;
    }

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
