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

package simbiotics.visualisation.graphics.drawers;


import cx3dp.gui.Vector3d;
import cx3dp.utilities.Cuboid;
import cx3dp.utilities.Matrix;
import cx3dp.utilities.Rectangle;
import simbiotics.utils.orientation.Axis;
import simbiotics.visualisation.graphics.render.GUICanvas;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;

import java.awt.*;
import java.io.Serializable;
import java.util.ArrayList;

public abstract class Drawer implements Serializable{

	@DomainBinding(target="drawers")
	public String drawer_id = "";
	@TypeBinding(type="drawers")
	public String drawer_type = "";

	public boolean active = true;

	protected GUICanvas canvas;
	private transient Graphics g;

	public Drawer(){}
	public Drawer(String drawer_type){
		this.drawer_type = drawer_type;
		this.drawer_id = drawer_type;
	}
	public void setDrawerId(String name){
		this.drawer_id = name;
	}
	public String getID(){
		return drawer_id;
	}
	public abstract void draw(Graphics g);

	public synchronized void paint(Graphics g) {
		if(!active)
			return;

		this.g = g;
		try{
			draw(g);
		}catch(Exception e){}
	}

	public void added(){}
	public void removed(){}

	protected void setColor(Color c) {
		g.setColor(c);
	}
	public void setCanvas(GUICanvas c) {
		this.canvas = c;
	}

	public void setActive(boolean active){
		this.active = active;
	}
	protected void drawLine(Vector3d start, Vector3d end){
		start = canvas.transformView(start);
		end = canvas.transformView(end);
		//start = start.applyTransform(canvas.getWorldMatrix());
		//end  = end.applyTransform(canvas.getWorldMatrix());

		int x1 = 0,
			x2 = 0,
			y1 = 0,
			y2 = 0;

		x1 = (int)(start.getX() * canvas.getScale());
		y1 = (int)(start.getY() * canvas.getScale());
		x2 = (int)(end.getX() * canvas.getScale());
		y2 = (int)(end.getY() * canvas.getScale());
		
		x1 = x1 + canvas.width/2 - (int)canvas.getCenter(Axis.X);
		x2 = x2 + canvas.width/2 - (int)canvas.getCenter(Axis.X);
		y1 = -(y1 - canvas.height/2) - (int)canvas.getCenter(Axis.Y);
		y2 = -(y2 - canvas.height/2) - (int)canvas.getCenter(Axis.Y);
		
		g.drawLine(x1, y1, x2, y2);
	}

	protected void drawLine(Vector3d start, Vector3d end, double thickness){
		thickness *= canvas.getScale();
		((Graphics2D) g).setStroke(new BasicStroke((float)(thickness)));
		drawLine(start, end);
	}

	protected void drawRect(Vector3d start, Vector3d end){
		int x1 = 0,x2=0,y1=0,y2=0;

		System.out.println("DRAW");
		start = canvas.transformView(start);
		end = canvas.transformView(end);
		//start = start.applyTransform(canvas.getWorldMatrix());
		//end  = end.applyTransform(canvas.getWorldMatrix());
		x1 = (int)(start.getX()* canvas.getScale());
		y1 = (int)(start.getY()* canvas.getScale());
		x2 = (int)(end.getX()* canvas.getScale());
		y2 = (int)(end.getY()* canvas.getScale());
		int x = Math.min(x1, x2);
		int y = Math.max(y1, y2);

		g.drawRect(x + canvas.width / 2 - (int)canvas.getCenter(Axis.X), -(y - canvas.height / 2) - (int)canvas.getCenter(Axis.Y), Math.abs(x1 - x2), Math.abs(y1 - y2));
	}


	protected void fillRect(Vector3d start, Vector3d end){
		int x1 = 0,x2=0,y1=0,y2=0;

		canvas.transformView(start);
		canvas.transformView(end);
		//start = start.applyTransform(canvas.getWorldMatrix());
		//end  = end.applyTransform(canvas.getWorldMatrix());
		x1 = (int)(start.getX()* canvas.getScale());
		y1 = (int)(start.getY()* canvas.getScale());
		x2 = (int)(end.getX()* canvas.getScale());
		y2 = (int)(end.getY()* canvas.getScale());
		int x = Math.min(x1, x2);
		int y = Math.max(y1, y2);

		g.fillRect(x + canvas.width / 2 - (int)canvas.getCenter(Axis.X), -(y - canvas.height / 2) - (int)canvas.getCenter(Axis.Y), Math.abs(x1 - x2), Math.abs(y1 - y2));
	}

	protected void drawOval(Vector3d start, Vector3d end){
		int x1 = 0,x2=0,y1=0,y2=0;

		canvas.transformView(start);
		canvas.transformView(end);
		//start = start.applyTransform(canvas.getWorldMatrix());
		//end  = end.applyTransform(canvas.getWorldMatrix());
		x1 = (int)(start.getX()* canvas.getScale());
		y1 = (int)(start.getY()* canvas.getScale());
		x2 = (int)(end.getX()* canvas.getScale());
		y2 = (int)(end.getY()* canvas.getScale());
		int x = Math.min(x1, x2);
		int y = Math.max(y1, y2);

		g.drawOval(x + canvas.width / 2 - (int)canvas.getCenter(Axis.X), -(y - canvas.height / 2) - (int)canvas.getCenter(Axis.Y), Math.abs(x1 - x2), Math.abs(y1 - y2));
	}

	protected void fillOval(Vector3d start, Vector3d end){
		int x1 = 0,
			x2 = 0,
			y1 = 0,
			y2 = 0;
		start = canvas.transformView(start);
		end  = canvas.transformView(end);
		x1 = (int)(start.getX()* canvas.getScale());
		y1 = (int)(start.getY()* canvas.getScale());
		x2 = (int)(end.getX()* canvas.getScale());
		y2 = (int)(end.getY()* canvas.getScale());
		int x = Math.min(x1, x2);
		int y = Math.max(y1, y2);
		
		g.fillOval(x + canvas.width / 2 - (int)canvas.getCenter(Axis.X), -(y - canvas.height / 2) - (int)canvas.getCenter(Axis.Y), Math.abs(x1 - x2), Math.abs(y1 - y2));
	}
	
/* DRAWING A ROD *///=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-
	protected void drawRod(Vector3d start, Vector3d end, double radius){
		//fillRect(start, end);
		drawCircle(start, radius);
		drawCircle(end, radius);
	}
//=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-


	protected void drawCircle(Vector3d start, double radius){
		int x1 = 0,x2=0,y1=0,y2=0;
		radius = Math.max(radius* canvas.getScale(),2);

		start = canvas.transformView(start);
		//start = start.applyTransform(canvas.getWorldMatrix());
		x1 = (int)(start.getX()* canvas.getScale()-radius);
		y1 = (int)(start.getY()* canvas.getScale()-radius);
		x2 = (int)(start.getX()* canvas.getScale()+radius);
		y2 = (int)(start.getY()* canvas.getScale()+radius);
		int x = Math.min(x1, x2);
		int y = Math.max(y1, y2);

		g.fillOval(x + canvas.width / 2 - (int)canvas.getCenter(Axis.X), -(y - canvas.height / 2) - (int)canvas.getCenter(Axis.Y), Math.abs(x1 - x2), Math.abs(y1 - y2));
		
	}
	
	protected void drawCyrcleEmpty(Vector3d start,double radius){
		int x1 = 0,x2=0,y1=0,y2=0;
		radius = Math.max(radius* canvas.getScale(),2);

		canvas.transformView(start);
		//start = start.applyTransform(canvas.getWorldMatrix());
		x1 = (int)(start.getX()* canvas.getScale()-radius);
		y1 = (int)(start.getY()* canvas.getScale()-radius);
		x2 = (int)(start.getX()* canvas.getScale()+radius);
		y2 = (int)(start.getY()* canvas.getScale()+radius);
		int x = Math.min(x1, x2);
		int y = Math.max(y1, y2);

		g.drawOval(x + canvas.width / 2 - (int)canvas.getCenter(Axis.X), -(y - canvas.height / 2) - (int)canvas.getCenter(Axis.Y), Math.abs(x1 - x2), Math.abs(y1 - y2));
	}
	
	protected void drawCyrcleUnsacaled(Vector3d start,double radius){
		int x1 = 0,x2=0,y1=0,y2=0;

		canvas.transformView(start);
		//start = start.applyTransform(canvas.getWorldMatrix());
		x1 = (int)(start.getX()* canvas.getScale()-radius/2);
		y1 = (int)(start.getY()* canvas.getScale()-radius/2);
		x2 = (int)(start.getX()* canvas.getScale()+radius/2);
		y2 = (int)(start.getY()* canvas.getScale()+radius/2);
		int x = Math.min(x1, x2);
		int y = Math.max(y1, y2);

		g.fillOval(x+ canvas.width/2- (int)canvas.getCenter(Axis.X), -(y- canvas.height/2)- (int)canvas.getCenter(Axis.Y), Math.abs(x1-x2), Math.abs(y1-y2));
	}
	
	protected void drawCircle(Vector3d start, double radius, int offsetx){
		int x1 = 0,x2=0,y1=0,y2=0;
		radius = Math.max(radius* canvas.getScale(),2);

		start = canvas.transformView(start);

		//start = start.applyTransform(canvas.getWorldMatrix());
		x1 = (int)(start.getX()* canvas.getScale()-radius/2);
		y1 = (int)(start.getY()* canvas.getScale()-radius/2);
		x2 = (int)(start.getX()* canvas.getScale()+radius/2);
		y2 = (int)(start.getY()* canvas.getScale()+radius/2);
		int x = Math.min(x1, x2);
		int y = Math.max(y1, y2);

		g.fillOval(x + canvas.width / 2 - (int)canvas.getCenter(Axis.X) + offsetx, -(y - canvas.height / 2) - (int)canvas.getCenter(Axis.Y), Math.abs(x1 - x2), Math.abs(y1 - y2));
	}

	protected void drawString(Vector3d start,String str)
	{
		drawString(start, str, 0);
	}
	
	protected void drawString(Vector3d start,String str,int offset){

		start = canvas.transformView(start);

		//start = start.applyTransform(canvas.getWorldMatrix());
		int x = (int)(start.getX() * canvas.getScale());
		int y = (int)(start.getY() * canvas.getScale());

		g.drawString(str, x+ canvas.width/2- (int)canvas.getCenter(Axis.X), -(y- canvas.height/2)- (int)canvas.getCenter(Axis.Y)+offset);
	}

	private void drawThickLine(Graphics g, int x1, int y1, int x2, int y2, int thickness) {
		// The thick line is in fact a filled polygon
		int dX = x2 - x1;
		int dY = y2 - y1;
		// line length
		double lineLength = Math.sqrt(dX * dX + dY * dY);

		double scale = (double)(thickness) / (2 * lineLength);

		// The x,y increments from an endpoint needed to create a rectangle...
		double ddx = -scale * (double)dY;
		double ddy = scale * (double)dX;
		ddx += (ddx > 0) ? 0.5 : -0.5;
		ddy += (ddy > 0) ? 0.5 : -0.5;
		int dx = (int)ddx;
		int dy = (int)ddy;

		// Now we can compute the corner points...
		int xPoints[] = new int[4];
		int yPoints[] = new int[4];

		xPoints[0] = x1 + dx; yPoints[0] = y1 + dy;
		xPoints[1] = x1 - dx; yPoints[1] = y1 - dy;
		xPoints[2] = x2 - dx; yPoints[2] = y2 - dy;
		xPoints[3] = x2 + dx; yPoints[3] = y2 + dy;

		g.fillPolygon(xPoints, yPoints, 4);
	}

	protected void drawArrow(Graphics g,Vector3d pos, Vector3d dir) {

		//if(Matrix.norm(dir.toArray())<0.01) return; 
		int x = 0,xdir=0,y=0,ydir=0;

		pos = canvas.transformView(pos);
		dir = canvas.transformView(dir);
		//pos = pos.applyTransform(canvas.getWorldMatrix());
		//fdir  = dir.applyTransform(canvas.getWorldMatrix());
		x = (int)(pos.getX()* canvas.getScale());
		y = (int)(pos.getY()* canvas.getScale());
	
		
		
		xdir = (int)(dir.getX()* canvas.getScale());
		ydir = (int)(dir.getY()* canvas.getScale());
		double [] normdir = Matrix.normalize(dir.toArray());
		double [] perp = Matrix.crossProduct(normdir,new double[]{0,0,1});
		int perpx= (int) (perp[0]*10);
		int perpy = (int) (perp[1]*10);
		int normdirx = (int) (normdir[0]*10*Math.signum(Matrix.norm(dir.toArray())));
		int normdiry = (int) (normdir[1]*10*Math.signum(Matrix.norm(dir.toArray())));
	
		
		Graphics2D g2d = (Graphics2D)g;
		double aDir=Math.atan2(xdir,ydir);
		g2d.setColor(Color.black);
		int x2 = xdir+x; 
		int y2 = ydir+y;
		x = x+ canvas.width/2- (int)canvas.getCenter(Axis.X);
		y = -(y- canvas.height/2)- (int)canvas.getCenter(Axis.Y);
		x2= x2+ canvas.width/2- (int)canvas.getCenter(Axis.X);
		y2=-(y2- canvas.height/2)- (int)canvas.getCenter(Axis.Y);
		g.drawLine(x,y ,x2 ,y2 );
		g2d.setStroke(new BasicStroke(1f));					// make the arrow head solid even if dash pattern has been specified
		Polygon tmpPoly=new Polygon();
		int stroke = 2;
		int i1=12+(int)(stroke*2);
		int i2=6+(int)stroke;							// make the arrow head the same size regardless of the length length
		tmpPoly.addPoint(x,y);							// arrow tip
		tmpPoly.addPoint(x+perpx-normdirx,y+perpy-normdiry);
//		tmpPoly.addPoint(x2+xCor(i2,aDir),y2+yCor(i2,aDir));
		tmpPoly.addPoint(x-perpx-normdirx,y-perpy-normdiry);
		tmpPoly.addPoint(x,y);							// arrow tip
		g2d.drawPolygon(tmpPoly);
		//g2d.fillPolygon(tmpPoly);						// remove this line to leave arrow head unpainted
	}
	
	protected void drawCuboid(Cuboid d2) {
		for (Rectangle r : d2.getSides()) {
			ArrayList<Vector3d> temp = r.edges();
			drawLine(temp.get(0), temp.get(1));
			drawLine(temp.get(0), temp.get(2));
			drawLine(temp.get(3), temp.get(1));
			drawLine(temp.get(3), temp.get(2));
		}	
	}

	private Color hold_colour;
	
	protected void setColorHalfIntensity(){
		this.hold_colour = this.g.getColor();
		Color c = new Color(hold_colour.getRed(), hold_colour.getGreen(), hold_colour.getBlue(), hold_colour.getAlpha()/2);
		this.setColor(c);
	}
	
	protected void setColorOriginalIntensity(){
		this.setColor(hold_colour);
	}


}
