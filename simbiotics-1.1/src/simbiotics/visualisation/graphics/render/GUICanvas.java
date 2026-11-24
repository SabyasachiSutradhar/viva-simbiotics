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

package simbiotics.visualisation.graphics.render;
import static cx3dp.utilities.Matrix.mult;

import simbiotics.utils.orientation.Axis;
import simbiotics.visualisation.graphics.drawers.Drawer;
import cx3dp.gui.Vector3d;
import cx3dp.simulation.SimulationState;
import cx3dp.utilities.Cuboid;
import cx3dp.utilities.Matrix;
import simbiotics.visualisation.ui.MouseInterface;

import java.awt.*;
import java.io.Serializable;
import java.util.ArrayList;




public class GUICanvas extends Component implements Serializable{

	// canvas size
	public int width  = 800;
	public int height = 800;

	// drawers
	private ArrayList<Drawer> drawers_applied;

	// matrices
	private double[][] view_matrix     = generatePerspectiveMatrix();
	private double[][] world_matrix    = generateIdentityMatrix();
	private double[][][] rotation_matrices;

	// Keep track of rotation and camera coordinates
	public double[] alpha;
	public double[] center_position;

	// region of interest
	private Cuboid roi;

	// view scaling
	public static double basescale = 2;
	protected double scale = basescale;

	///////////////////////////////////////////////////////////
	/////////		Constructors					///////////
	///////////////////////////////////////////////////////////

	public GUICanvas(){
		view_matrix = generatePerspectiveMatrix();
		center_position = new double[3];
		alpha = new double[3];
		rotation_matrices = new double[4][][];
		rotation_matrices[Axis.X.ordinal()] = generateIdentityMatrix();
		rotation_matrices[Axis.Y.ordinal()] = generateIdentityMatrix();
		rotation_matrices[Axis.Z.ordinal()] = generateIdentityMatrix();
	}



	///////////////////////////////////////////////////
	/////////		Rendering				///////////
	///////////////////////////////////////////////////

	/** Paint the world **/
	public void paint(Graphics g){
		// paint the background colour
		g.setColor(ColourSchemeManager.background_colour);
		g.fillRect(0, 0, 3000, 3000);

		// paint all the drawers
		synchronized(g){
			super.paint(g);
			if(drawers_applied != null)
				for(Drawer d : drawers_applied)
					d.paint(g);
		}
	}



	///////////////////////////////////////////////////
	/////////		Transformations			///////////
	///////////////////////////////////////////////////

	/** Get the view matrix of a position by passing it through the matrix calculation pipeline
	 *
	 * @param position	the position to be transformed by the view
	 * @return			the transformed projection matrix of the position
	 */
	public Vector3d transformView(Vector3d position){
		view_matrix = generatePerspectiveMatrix();
		position = position.applyTransform(world_matrix);
		//position = position.applyTransform(generateTransformationMatrix(0, 100, 0));
		//position = position.applyTransform(view_matrix);
		//position = position.applyTransform(Matrix.mult(world_matrix, view_matrix));
		return position;
	}



	///////////////////////////////////////////////////
	/////////		Rotation 				///////////
	///////////////////////////////////////////////////

	public void rotate(Axis axis, double[][] matrix, double angle){
		switch(axis){
			case X:

				break;
			case Y:

				break;
			case Z:

				break;
		}
	}

	public void rotateX(double[][] matrix, double angle){
		matrix[0][0] = 1;		matrix[0][1] = 0;					matrix[0][2] = 0;					matrix[0][3] = 0;
		matrix[1][0] = 0;		matrix[1][1] = Math.cos(angle);		matrix[1][2] = Math.sin(angle);		matrix[1][3] = 0;
		matrix[2][0] = 0;		matrix[2][1] = -Math.sin(angle);	matrix[2][2] = Math.cos(angle);		matrix[2][3] = 0;
		matrix[3][0] = 0;		matrix[3][1] = 0;					matrix[3][2] = 0;					matrix[3][3] = 1;
		setWorldMatrix(mult(mult(matrix, rotation_matrices[Axis.Y.ordinal()]), rotation_matrices[Axis.Z.ordinal()]));
	}

	public void rotateY(double[][] matrix, double angle){
		matrix[0][0] = Math.cos(angle);		matrix[0][1] = 0;		matrix[0][2] = Math.sin(angle);		matrix[0][3] = 0;
		matrix[1][0] = 0;					matrix[1][1] = 1;		matrix[1][2] = 0;					matrix[0][3] = 0;
		matrix[2][0] = -matrix[0][2];		matrix[2][1] = 0;		matrix[2][2] = matrix[0][0];		matrix[0][3] = 0;
		matrix[3][0] = 0;					matrix[3][1] = 0;		matrix[3][2] = 0;					matrix[3][3] = 1;
		setWorldMatrix(mult(mult(rotation_matrices[Axis.X.ordinal()], matrix), rotation_matrices[Axis.Z.ordinal()]));
	}

	public void rotateZ(double[][] matrix, double angle){
		matrix[0][0] = Math.cos(angle);		matrix[0][1] = -Math.sin(angle); matrix[0][2] = 0;			matrix[0][3] = 0;
		matrix[1][0] = Math.sin(angle);   	matrix[1][1] = Math.cos(angle);  matrix[1][2] = 0;			matrix[0][3] = 0;
		matrix[2][0] = 0;		        	matrix[2][1] = 0;		   		 matrix[2][2] = 1;			matrix[0][3] = 0;
		matrix[3][0] = 0;					matrix[3][1] = 0;				 matrix[3][2] = 0;			matrix[3][3] = 1;
		setWorldMatrix(mult(mult(rotation_matrices[Axis.X.ordinal()], rotation_matrices[Axis.Y.ordinal()]), rotation_matrices[Axis.Z.ordinal()]));
	}

	/** Rotation functions **/
	public void rotateAroundZ(double a) {
		setRotationAroundZ(alpha[Axis.Z.ordinal()] + a);
	}
	public void rotateAroundY(double a) {
		setRotationAroundY(alpha[Axis.Y.ordinal()] + a);
	}
	public void rotateAroundX(double a) {
		setRotationAroundX(alpha[Axis.X.ordinal()] + a);
	}

	/** Getters and setters **/
	public void setCenter(Axis axis, double center){
		this.center_position[axis.ordinal()] = center;
	}
	public double getCenter(Axis axis){
		return center_position[axis.ordinal()];
	}
	public void moveCenter(Axis axis, double speed){
		center_position[axis.ordinal()] += speed;
	}

	public void setScale(double scale) {
		this.scale = scale;
	}
	public double getScale() {
		return scale;
	}
	public void setRotationAroundX(double a){
		alpha[Axis.X.ordinal()] = a;
		rotation_matrices[Axis.X.ordinal()][0][0] = 1;		rotation_matrices[Axis.X.ordinal()][0][1] = 0;							rotation_matrices[Axis.X.ordinal()][0][2] = 0;						rotation_matrices[Axis.X.ordinal()][0][3] = 0;
		rotation_matrices[Axis.X.ordinal()][1][0] = 0;		rotation_matrices[Axis.X.ordinal()][1][1] = Math.cos(alpha[Axis.X.ordinal()]);		rotation_matrices[Axis.X.ordinal()][1][2] = Math.sin(alpha[Axis.X.ordinal()]);	rotation_matrices[Axis.X.ordinal()][1][3] = 0;
		rotation_matrices[Axis.X.ordinal()][2][0] = 0;		rotation_matrices[Axis.X.ordinal()][2][1] = -Math.sin(alpha[Axis.X.ordinal()]);		rotation_matrices[Axis.X.ordinal()][2][2] = Math.cos(alpha[Axis.X.ordinal()]);	rotation_matrices[Axis.X.ordinal()][2][3] = 0;
		rotation_matrices[Axis.X.ordinal()][3][0] = 0;		rotation_matrices[Axis.X.ordinal()][3][1] = 0;				            rotation_matrices[Axis.X.ordinal()][3][2] = 0;			            rotation_matrices[Axis.X.ordinal()][3][3] = 1;
		setWorldMatrix(mult(mult(rotation_matrices[Axis.X.ordinal()], rotation_matrices[Axis.Y.ordinal()]), rotation_matrices[Axis.Z.ordinal()]));

	}
	public void setRotationAroundY(double a){
		alpha[Axis.Y.ordinal()] = a;
		rotation_matrices[Axis.Z.ordinal()][0][0] = Math.cos(a);		rotation_matrices[Axis.Z.ordinal()][0][1] = 0;		rotation_matrices[Axis.Z.ordinal()][0][2] = Math.sin(a);				rotation_matrices[Axis.Z.ordinal()][0][3] = 0;
		rotation_matrices[Axis.Z.ordinal()][1][0] = 0;				rotation_matrices[Axis.Z.ordinal()][1][1] = 1;		rotation_matrices[Axis.Z.ordinal()][1][2] = 0;						rotation_matrices[Axis.Z.ordinal()][1][3] = 0;
		rotation_matrices[Axis.Z.ordinal()][2][0] = -rotation_matrices[Axis.Z.ordinal()][0][2];		rotation_matrices[Axis.Z.ordinal()][2][1] = 0;		rotation_matrices[Axis.Z.ordinal()][2][2] = rotation_matrices[Axis.Z.ordinal()][0][0];				rotation_matrices[Axis.Z.ordinal()][2][3] = 0;
		rotation_matrices[Axis.Z.ordinal()][3][0] = 0;				rotation_matrices[Axis.Z.ordinal()][3][1] = 0;		rotation_matrices[Axis.Z.ordinal()][3][2] = 0;			            rotation_matrices[Axis.Z.ordinal()][3][3] = 1;
		setWorldMatrix(mult(mult(rotation_matrices[Axis.X.ordinal()], rotation_matrices[Axis.Y.ordinal()]), rotation_matrices[Axis.Z.ordinal()]));
	}
	public void setRotationAroundZ(double a){
		alpha[Axis.Z.ordinal()] = a;
		rotation_matrices[Axis.Y.ordinal()][0][0] = Math.cos(a);		rotation_matrices[Axis.Y.ordinal()][0][1] = -Math.sin(a); rotation_matrices[Axis.Y.ordinal()][0][2] = 0;			rotation_matrices[Axis.Y.ordinal()][0][3] = 0;
		rotation_matrices[Axis.Y.ordinal()][1][0] = Math.sin(a);   	rotation_matrices[Axis.Y.ordinal()][1][1] = Math.cos(a);  rotation_matrices[Axis.Y.ordinal()][1][2] = 0;			rotation_matrices[Axis.Y.ordinal()][1][3] = 0;
		rotation_matrices[Axis.Y.ordinal()][2][0] = 0;		        rotation_matrices[Axis.Y.ordinal()][2][1] = 0;		    rotation_matrices[Axis.Y.ordinal()][2][2] = 1;			rotation_matrices[Axis.Y.ordinal()][2][3] = 0;
		rotation_matrices[Axis.Y.ordinal()][3][0] = 0;				rotation_matrices[Axis.Y.ordinal()][3][1] = 0;			rotation_matrices[Axis.Y.ordinal()][3][2] = 0;			rotation_matrices[Axis.Y.ordinal()][3][3] = 1;
		setWorldMatrix(mult(mult(rotation_matrices[Axis.X.ordinal()], rotation_matrices[Axis.Y.ordinal()]), rotation_matrices[Axis.Z.ordinal()]));

	}




	///////////////////////////////////////////////////
	/////////		Utility 				///////////
	///////////////////////////////////////////////////

	/** Show the top view **/
	public void showTop() {
		resetView();
		setRotationAroundX(Math.PI / 2);
	}

	/** Show the side view **/
	public void showSide() {
		resetView();
		setRotationAroundY(Math.PI / 2);
	}

	/** Reset the camera view **/
	public void resetView(){
		// reset the matrices

		rotation_matrices[Axis.X.ordinal()] = generateIdentityMatrix();
		rotation_matrices[Axis.Y.ordinal()] = generateIdentityMatrix();
		rotation_matrices[Axis.Z.ordinal()] = generateIdentityMatrix();
		world_matrix = new double [][]{
				new double[]{1,0,0},
				new double[]{0,1,0},
				new double[]{0,0,1}
		};
		view_matrix = new double [][]{
				new double[]{1,0,0},
				new double[]{0,1,0},
				new double[]{0,0,1}
		};

		// reset the orientation variables
		alpha[Axis.Z.ordinal()] = 0;
		alpha[Axis.Y.ordinal()] = 0;
		alpha[Axis.X.ordinal()] = 0;
		center_position[Axis.X.ordinal()] = 0;
		center_position[Axis.Y.ordinal()] = 0;
		scale = basescale;
		MouseInterface.getInstance().totalClicks = 0;

	}

	/** Optimize the view to the region of interest **/
	public void optimizeViewToRoi() {
		double[] max = getRoi().getUpperLeftCornerFront();
		double[] min = getRoi().getLowerRightCornerBack();
		double[] diff = Matrix.subtract(max, min);
		
		double[] unscaledindraw = toDrawSpaceUnscaled(diff);
		
		double xscale = (width*1)/(unscaledindraw[0]+1);
		double yscale = (height*1)/(unscaledindraw[1]+1);
		this.scale = Math.min(xscale, yscale);
		double[] center =  roi.getCenter();
		center = toDrawSpaceUnscaled(center);
		center_position[Axis.X.ordinal()] = ((int)(center[0]*scale));
		center_position[Axis.Y.ordinal()] = -((int)(center[1]*scale));
	}

	private double[] toDrawSpaceUnscaled(double [] p) {
		Vector3d start = new Vector3d(p);
		start = start.applyTransform(this.getWorldMatrix());
		start = start.applyTransform(this.getViewMatrix());
		return new double[] {start.getX() , start.getY()};
	}



	///////////////////////////////////////////////////////////
	/////////		Matrix generation				///////////
	///////////////////////////////////////////////////////////

	/**
	 * Generate a transformation matrix
	 * @param x_t	x transformation
	 * @param y_t 	y transformation
	 * @param z_t	z transformation
	 * @return		resulting transformation matrix (4x4)
	 */
	public double[][] generateTransformationMatrix(double x_t, double y_t, double z_t){
		double[][] transformation_matrix = generateIdentityMatrix();
		transformation_matrix[0][3] = x_t;
		transformation_matrix[1][3] = y_t;
		transformation_matrix[2][3] = z_t;
		return transformation_matrix;
	}

	/**
	 *  Generate a perspective projection matrix (4x4)
	 */
	public double[][] generatePerspectiveMatrix(){
		double[] fov = new double[]{90, 10};
		double z_far = 50;
		double z_near = 0;

		double[][] perspective_matrix = new double[4][4];
		perspective_matrix[0][0] = Math.atan2(fov[0], 2);
		perspective_matrix[0][1] = 0;
		perspective_matrix[0][2] = 0;
		perspective_matrix[0][3] = 0;
		perspective_matrix[1][0] = 0;
		perspective_matrix[1][1] = Math.atan2(fov[1], 2);
		perspective_matrix[1][2] = 0;
		perspective_matrix[1][3] = 0;
		perspective_matrix[2][0] = 0;
		perspective_matrix[2][1] = 0;
		perspective_matrix[2][2] = -((z_far + z_near) / (z_far - z_near));
		perspective_matrix[2][3] = -((2 * (z_far * z_near)) / z_far - z_near);
		perspective_matrix[3][0] = 0;
		perspective_matrix[3][1] = 0;
		perspective_matrix[3][2] = 0;
		perspective_matrix[3][3] = 0;

		return perspective_matrix;
	}



	/**
	 *  Generate an identity matrix (4x4)
	 */
	public double[][] generateIdentityMatrix(){
		return new double [][]{
				new double[]{1,0,0,0},
				new double[]{0,1,0,0},
				new double[]{0,0,1,0},
				new double[]{0,0,0,1}
		};
	}



	///////////////////////////////////////////////////////
	/////////		Getters n setters			///////////
	///////////////////////////////////////////////////////

	public void setRoi(Cuboid roi){
		this.roi = roi;
	}
	public Cuboid getRoi() {
		if(roi ==null) roi = new Cuboid(SimulationState.getLocal().min_boundary, SimulationState.getLocal().max_boundary);
		return roi;
	}
	public void setViewingSize(int width, int height){
		this.width = width;
		this.height = height;
	}
	public void setWorldMatrix(double[][] world_matrix) {
		this.world_matrix = world_matrix;
	}
	public double [][] getWorldMatrix() {
		return world_matrix;
	}
	public void setView_matrix(double[][] view_matrix) {
		this.view_matrix = view_matrix;
	}
	public double[][] getViewMatrix(){
		return view_matrix;
	}
	public void setDrawersApplied(ArrayList<Drawer> drawers_applied) {
		this.drawers_applied = drawers_applied;
	}
	public ArrayList<Drawer> getDrawersApplied() {
		return drawers_applied;
	}


}
