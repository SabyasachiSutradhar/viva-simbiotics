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

/**
 * ###################UNFINISHED COMPLETELY NOT WORKING ATM############################
 * Cleaned by Andreas Hauri 01.06.2010
 */

package simbiotics.core.objects;

import static cx3dp.utilities.Matrix.norm;
import static cx3dp.utilities.Matrix.normalize;
import static cx3dp.utilities.Matrix.subtract;

import simbiotics.library.agents.Cell;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.geometry.Sphere;
import simbiotics.plugs.base.Geometry;
import simbiotics.library.devices.measure.BondDetector;
import simbiotics.library.models.dna_hydrogel.util.DNAHybridisation;
import simbiotics.core.engine.Constants;
import simbiotics.core.model.World;
import cx3dp.spacialOrganisation.SpaceNodeFacade;
import cx3dp.utilities.Matrix;
import simbiotics.plugs.interfaces.iInteractionMechanism;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;


/**
 * This class represents an physical bond between two geometries.
 * It can represent a surface-mediated adhesion mechanism.
 * 
 * It works as a spring, with
 * a resting length and a spring constant, used to compute a force along the vector
 * joining the two ends, depending on the actual length. (Note that it is considered as a
 * real unique spring and not a linear spring constant as in PhysicalCylinder)
 *  
 * @author Jonathan Naylor, fredericzubler
 *
 */

public class PhysicalBond implements Serializable {

	public int id;
	public boolean alive = false;
	public boolean broken = false;
	public String bond_type;
	public String bond_geometry;
	public boolean unbreakable = false;

	public double last_run = -1;

	public Geometry geometry_a;
	public Geometry geometry_b;

	public double extension;
	public double[] orientation;
	public double spring_constant;
	public double extension_percentage;
	public double spring_offset;
	public double resting_length = 0;

	public boolean effects_a = true;
	public boolean effects_b = true;

	public iInteractionMechanism template;

	public String interaction_id;


	///////////////////////////////////////////////
	/////////// 	Constructors		///////////
	///////////////////////////////////////////////

	public PhysicalBond(){
		id = World.getInstance().getPhysicalBondCounter().incrementAndGet();
	}
	public PhysicalBond(Geometry geometry_a, Geometry geometry_b, iInteractionMechanism bond_template){
		this();
		setBondType("cell_cell");
		this.geometry_a = geometry_a;
		this.geometry_b = geometry_b;
		this.spring_constant = bond_template.getSpringConstant();
		this.spring_offset = bond_template.getSpringOffset();
		this.extension_percentage = bond_template.getExtensionPercentage();
		this.orientation = normalize(World.getInstance().getShortestVectorBetween(geometry_a, geometry_b));
	}
	public PhysicalBond(Geometry geometry_a, Geometry geometry_b, iInteractionMechanism bond_template, String interaction_id){
		this();
		setBondType("cell_cell");
		this.geometry_a = geometry_a;
		this.geometry_b = geometry_b;
		this.spring_constant = bond_template.getSpringConstant();
		this.spring_offset = bond_template.getSpringOffset();
		this.extension_percentage = bond_template.getExtensionPercentage();
		this.orientation = normalize(World.getInstance().getShortestVectorBetween(geometry_a, geometry_b));
		this.interaction_id = interaction_id;
	}
	public PhysicalBond(Geometry geometry_a, Geometry geometry_b, double spring_constant){
		this();
		setBondType("cell_cell");
		this.geometry_a = geometry_a;
		this.geometry_b = geometry_b;
		this.spring_constant = spring_constant;
		this.spring_offset = Constants.get("SPRING_OFFSET");
		this.extension_percentage = Constants.get("SPRING_EXTENSION");
		this.orientation = normalize(World.getInstance().getShortestVectorBetween(geometry_a, geometry_b));
	}
	public PhysicalBond(Geometry geometry, double[] location, iInteractionMechanism bond_template){
		this(geometry, location, bond_template.getSpringConstant());
		this.spring_offset = bond_template.getSpringOffset();
		this.extension_percentage = bond_template.getExtensionPercentage();
	}
	public PhysicalBond(Geometry geometry, double[] location, iInteractionMechanism bond_template, String interaction_id){
		this(geometry, location, bond_template.getSpringConstant());
		this.spring_offset = bond_template.getSpringOffset();
		this.extension_percentage = bond_template.getExtensionPercentage();
		this.interaction_id = interaction_id;
	}
	public PhysicalBond(Geometry geometry, double[] location, double spring_constant){
		this();
		Sphere surface_geometry = new Sphere(geometry.getAgent(), 0, false);
		surface_geometry.setSoNode(World.getInstance().getSpatialOrganizationNodeInstance(location.clone(), surface_geometry));
		setBondType("cell_surface");
		this.spring_constant = spring_constant;
		this.spring_offset = Constants.get("SPRING_OFFSET");
		this.extension_percentage = Constants.get("SPRING_EXTENSION");
		this.geometry_a = geometry;
		this.geometry_b = surface_geometry;
		this.orientation = normalize(World.getInstance().getShortestVectorBetween(geometry_a, geometry_b));
	}



	///////////////////////////////////////////////
	/////////// 	Functions			///////////
	///////////////////////////////////////////////

	public synchronized void apply(){

		// ensure the bond is only applied once upon create (bond cells will try to 'apply' the bond, resulting in a miscount, this if statement ensures it is only counted once
		if(alive || broken)
			return;
		alive = true;
		BondDetector.bondFormed();
	}

	public synchronized void destroy(){

		if(unbreakable)
			return;

		// ensure the bond is only destroyed once upon create (bond cells will try to 'apply' the bond, resulting in a miscount, this if statement ensures it is only removed once
		if(!alive || broken)
			return;

		alive = false;
		broken = true;
		extension = 0;
		geometry_a.removePhysicalBond(this);
		geometry_b.removePhysicalBond(this);
		BondDetector.bondBroken();
		if(bond_type.equals("cell_surface")){
			World.getInstance().removeGeometry(geometry_b);
			((Cell)geometry_a.getAgent()).<CellAdhesion> getCellModuleByKeyCasted("cell_adhesion").surfaceBondBroken();
		}else if(bond_type.equals("cell_cell")){
			CellAdhesion adhesion_module = ((Cell)geometry_a.getAgent()).getCellModuleByKeyCasted("cell_adhesion");
			if(adhesion_module != null)
				adhesion_module.cellBondBroken();
			adhesion_module = ((Cell)geometry_b.getAgent()).getCellModuleByKeyCasted("cell_adhesion");
			if(adhesion_module != null)
				adhesion_module.cellBondBroken();
		}else if(bond_type.equals("hybridisation")){
			DNAHybridisation hybridisation = ((Cell)geometry_a.getAgent()).getCellModuleByKeyCasted("dna_hybridisation");
			System.out.println(hybridisation);
			if(hybridisation != null)
				hybridisation.displace();
			hybridisation = ((Cell)geometry_b.getAgent()).getCellModuleByKeyCasted("dna_hybridisation");
			if(hybridisation != null)
				hybridisation.displace();
		}
	}

	public synchronized void run(){

		double time = World.getInstance().getWorldTime();
		if(last_run == time)
			return;
		last_run = time;

		// get the line between the points (axis of force)
		double[] line = World.getInstance().getShortestVectorBetween(geometry_a, geometry_b);

		// get the length of this line
		double actual_length = norm(line);
		orientation = normalize(line);

		// calculate the resting length
		double resting_length = getRestingLength();
		resting_length += resting_length * spring_offset;

		// calculate the extension - exit if the spring is compressed rather than extended
		extension = actual_length - resting_length;

		if(extension < 0)
			return;


		// if the extension is larger than the maximum extension then break the bond and exit the function
		if(extension > resting_length * extension_percentage){
			destroy();
			return;
		}
	}

	public double[] getForceOn(Geometry geometry){
		return Matrix.scalarMult((geometry.getId() == geometry_a.getId() ? -1 : 1) * spring_constant * extension, orientation);
	}

	public synchronized double getRestingLength(){
		return resting_length == 0 ? geometry_a.getRadius() + geometry_b.getRadius() : resting_length;
	}

	///////////////////////////////////////////////////////
	/////////// 	Getters and Setters			///////////
	///////////////////////////////////////////////////////

	public synchronized SpaceNodeFacade getFirstSoNode() {
		return this.geometry_a.getSoNode();
	}
	public synchronized SpaceNodeFacade getSecondSoNode() {
		return this.geometry_b.getSoNode();
	}
	public synchronized Geometry getFirstPhysicalObject() {
		return getPhysicalA();
	}
	public synchronized Geometry getSecondPhysicalObject() {
		return getPhysicalB();
	}
	public synchronized boolean effectsA() {
		return effects_a;
	}
	public synchronized void setEffectsA(boolean effects_a) {
		this.effects_a = effects_a;
	}
	public synchronized  boolean effectsB() {
		return effects_b;
	}
	public synchronized void setEffectsB(boolean effects_b) {
		this.effects_b = effects_b;
	}
	public synchronized Geometry getOppositeGeometry(Geometry geometry) {
		if(geometry.so_node.getID() == geometry_a.getSoNode().getID())
			return getPhysicalB();
		else
			return getPhysicalA();
	}
	public synchronized SpaceNodeFacade getOppositeSpatialOrganizationNode(SpaceNodeFacade soNode) {
		if(soNode.getID() == geometry_a.getSoNode().getID())
			return geometry_b.getSoNode();
		else
			return geometry_a.getSoNode();
	}
	public double[] getFirstEndLocation(){
		return geometry_a.getSoNode().getPosition();
	}
	public double[] getSecondEndLocation(){
		return geometry_b.getSoNode().getPosition();
	}
	public String toString(){
		return "My name is Bond, PhysicalBond ("+hashCode()+")";
	}

	public synchronized double getSpringConstant() {
		return spring_constant;
	}
	public synchronized void setSpringConstant(double springConstant) {
		this.spring_constant = springConstant;
	}
	public void setID(int iD) {
		id = iD;
	}
	public int getID() {
		return id;
	}
	private Geometry getPhysicalA(){
		return geometry_a;
	}
	private Geometry getPhysicalB(){
		return geometry_b;
	}
	public double getActualLength(){
		return norm(subtract(getFirstEndLocation(),getSecondEndLocation()));
	}
	public boolean isAlive(){
		return alive;
	}
	public boolean equals(Object o){
		if(o instanceof PhysicalBond)
			return ((PhysicalBond)o).id == this.id;

		return false;
	}
	public void setBondType(String bond_type){
		this.bond_type = bond_type;
	}
	public String getBondType(){
		return bond_type;
	}
	public boolean isBondOfType(String bond_type){
		return this.bond_type.equals(bond_type);
	}
	public void setSpringOffset(double spring_offset){
		this.spring_offset = spring_offset;
	}
	public void setExtensionPercentage(double extension_percentage){
		this.extension_percentage = extension_percentage;
	}
	public void setBondGeometry(String bond_geometry){
		this.bond_geometry = bond_geometry;
	}
	public String getBondGeometry(){
		return bond_geometry;
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	public void deserialize(DataInputStream is) throws IOException {

	}

	public void serialize(DataOutputStream os) throws IOException {

	}


	public void forceRestingLength(double length){
		this.resting_length = length;
	}
}
