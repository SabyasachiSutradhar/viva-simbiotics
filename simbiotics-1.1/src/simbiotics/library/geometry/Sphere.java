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

package simbiotics.library.geometry;

import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.Adherence;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.plugs.base.Agent;
import simbiotics.core.model.World;
import cx3dp.utilities.Matrix;

import java.awt.*;


/**
 * Created by jonny on 10/12/14.
 *
 * A spherical geometry which can represent a cellular body.
 */
public class Sphere extends Geometry {

	////////////////////////////////////////////////////////////
	//////////		Constructors 					////////////
	////////////////////////////////////////////////////////////

	public Sphere() {
		this(null);
	}
	public Sphere(Agent agent) {
		this(agent, Constants.get("SPHERE_DEFAULT_DIAMETER"), 1);
	}
	public Sphere(double birth_diameter) {
		this(null, birth_diameter, 1);
	}
	public Sphere(double birth_diameter, Adherence adherence){
		this(null, birth_diameter, 1);
		setAdherence(adherence.getValue());
	}
	public Sphere(double birth_diameter, Color colour){
		this(null, birth_diameter, Constants.get("SPHERE_DEFAULT_MASS"));
		setColor(colour);
	}
	public Sphere(double birth_diameter, double birth_mass){
		this(null, birth_diameter, birth_mass);
	}
	public Sphere(Agent agent, double birth_diameter){
		this(agent, birth_diameter, 1);
	}
	public Sphere(Agent agent, double birth_diameter, double birth_mass){
		super("sphere", agent);
		setBirthMass(birth_mass);
		setMass(birth_mass);
		setDiameter(birth_diameter);
		setBirthDiameter(birth_diameter);
	}
	public Sphere(double adherence, double birth_diameter, double birth_mass, boolean geometric){
		super("sphere", null);
		setBirthMass(birth_mass);
		setMass(birth_mass);
		setDiameter(birth_diameter);
		setBirthDiameter(birth_diameter);
		setAdherence(adherence);
		setGeometric(geometric);
	}
	public Sphere(Agent agent, double birth_diameter, boolean geometric){
		super("sphere");
		setAgent(agent);
		setGeometric(geometric);
		setBirthMass(1);
		setMass(1);
		setDiameter(birth_diameter);
		setBirthDiameter(birth_diameter);
	}
	public Sphere getCopy(){
		Sphere new_sphere = new Sphere(adherence, birth_diameter, birth_mass, geometric);
		new_sphere.color = color;
		new_sphere.mass = mass;
		new_sphere.density = density;
		return new_sphere;
	}



	////////////////////////////////////////////////////////////
	//////////			Utility 					////////////
	////////////////////////////////////////////////////////////

	/** Get the surface area of the sphere **/
	public double surfaceArea(){
		return 4 * Math.PI * Math.pow(getRadius(),2);
	}

	/** Set the sphere cell_radius from a given surface area **/
	public void setRadiusFromSurfaceArea(double s){
		setDiameter(2 * Math.sqrt(s / (4 * Math.PI)));
	}

	/** change the diameter of the sphere **/
	public void changeDiameter(double rate) {
		double dD = rate * Constants.get("TIME_STEP");
		setDiameter(getDiameter() + dD);
		if(getDiameter() < 0.01)
            setDiameter(0.01);
	}

	/** Get the volume of this sphere **/
	public double getVolume() {
		return (4.0/3.0) * Math.PI * diam*diam*diam/(2*2*2);
	}

	/** Set the volume of the sphere **/
	public void setDiameterByTargetVolume(double target_volume, boolean update_mass){
		setDiameter(Math.cbrt(target_volume * 1.90985932), update_mass);   		// 1.90985932 = 6/pi
	}

	public void setBirthDiameterByTargetVolume(double target_volume){
		setBirthDiameter(Math.cbrt(target_volume * 1.90985932));   		// 1.90985932 = 6/pi
	}

    /** Get the surface area of the sphere **/
    public double getSurfaceArea(){
        return 4 * Math.PI * (getRadius() * getRadius());
    }

	/** Returns true if the sphere contains the given point **/
	public boolean containsPoint(double[] position){
		double r = getDiameter() / 2;
		double cx = mass_location[0];
		double cy = mass_location[1];
		double cz = mass_location[2];
		double x = position[0];
		double y = position[1];
		double z = position[2];
		return Math.pow(x - cx, 2 ) + Math.pow(y - cy, 2 ) + Math.pow(z - cz, 2 ) < Math.pow(r, 2 );
	}



	////////////////////////////////////////////////////////////
	//////////		Division (mitosis) 				////////////
	////////////////////////////////////////////////////////////

	public Sphere divide(double ratio){

		// calculate the new masses
		double m1 = getMass() * ratio;
		double m2 = getMass() * (1 - ratio);

		double r1 = Maths.radiusOfSphere(m1 / density);
		double r2 = Maths.radiusOfSphere(m2 / density);

		direction = Maths.randomUnitVector();

		// initialise variables for locating cell positions
		World world = World.getInstance();
		int tries = 0;
		boolean position_found = false;
		double[]
			position_1 = new double[]{0.0, 0.0, 0.0},
			position_2 = new double[]{0.0, 0.0, 0.0},
			displace_1,
			displace_2;

		// while a new position can not be found for both parent and child cell
		while(!position_found){
			if(tries++ > 10)
				return null;

			PhysicsSolver physics = World.getInstance().getPhysicsSolver();
			if(physics.is2D()){
				direction[physics.axis.ordinal()] = 0.0;
				mass_location[physics.axis.ordinal()] = 0.0;
			}
			direction = Matrix.normalize(direction);
			position_found = true;

			// get the new displacements
			displace_1 = Matrix.scalarMult(r1, direction);
			displace_2 = Matrix.scalarMult(-r2, direction);


			// get new positions based on these displacements
			position_1 = Matrix.add(mass_location, displace_1);
			position_2 = Matrix.add(mass_location, displace_2);

			// check if the new positions are within bounds
			position_1 = world.positionIntoBounds(position_1);
			position_2 = world.positionIntoBounds(position_2);

			if(!world.positionInBounds(position_1) || !world.positionInBounds(position_2))
				position_found = false;

			// if cell can't be placed, find a new direction with which to divide the cell
			if(!position_found)
				direction = Maths.randomUnitVector();
		}

		// create the new Sphere
		Sphere new_sphere = new Sphere(birth_diameter);
		new_sphere.setColor(color);//ColourSchemeManager.mutateColour(color, 25));
		new_sphere.setDensity(density);
		new_sphere.setMass(m2, true);

		// adjust this cells variables
		setMass(m1, true);
		setMassLocation(position_1);

		// create new space node associated with the sphere and its position
		so_node.getNewInstance(position_2, new_sphere);

		return new_sphere;
	}
}
