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

import simbiotics.plugs.base.Agent;
import simbiotics.core.model.World;
import simbiotics.plugs.base.Geometry;
import cx3dp.gui.Vector3d;

import java.awt.*;
import java.util.ArrayList;


public class AgentDrawer extends Drawer{
	private String agentType;

	/** Constructor **/
	public AgentDrawer(String agentType){
		super();
		this.drawer_id = agentType;
		this.agentType = agentType;
	}

	/** Draw all the agents of the defined type **/
	public void draw(Graphics g){
		Color c = g.getColor();
		try{
			ArrayList<Agent> agents = World.getInstance().getAgents();
			for(int i = 0; i < agents.size(); i++){
				Agent agent = agents.get(i);
				if(!agent.getType().equals(agentType)) continue;
				drawAgent(g, agent);
			}
		}catch(Exception e){
			e.printStackTrace();
			System.out.println("AgentDrawer: error!");
		}
		g.setColor(c);
	}

	/** Draw an individual agent **/
	public void drawAgent(Graphics g, Agent a){
		Geometry geometry = a.getGeometry();
		if(geometry == null){
			System.out.println("AgentDrawer.draw() : Error! Null geometry - Agent[" + a.getType() + "]");
			return;
		}
		//System.out.println("AgentDrawer - agent: " + a.getType() + "\tgeometry: " + geometry.getId());
		g.setColor(geometry.getColor());
		drawCircle(new Vector3d(geometry.getSoNode().getPosition()), geometry.getDiameter() / 2);
	}

	/** Getters and setters **/
	public String getAgentType() {
		return agentType;
	}
	public void setAgentType(String agentType) {
		this.agentType = agentType;
	}
}
