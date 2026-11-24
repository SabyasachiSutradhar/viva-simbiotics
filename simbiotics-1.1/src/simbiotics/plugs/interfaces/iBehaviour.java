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

package simbiotics.plugs.interfaces;

import cx3dp.utilities.serialisation.CustomSerializable;

import java.io.Serializable;

/**
 * 
 * Classes implementing this interface can be added to a <code>Cell</code>, and be run.
 * They represent the biological model that CX3D is simulating.
 * 
 * @author fredericzubler
 *
 */
public interface iBehaviour extends Serializable, CustomSerializable {

	/** First execute/run all behaviours, then apply them all synchronously **/
	void execute();
	void apply();

	/** @return the <code>Cell</code> this module leaves in **/
	iAgent getAgent();

	/**@param cell the <code>Cell</code> this module lives in **/
	void setAgent(iAgent cell);
	
	/** Get a copy **/
	iBehaviour getCopy();
	iBehaviour divide(double ratio);

	/** If returns <code>true</code>, this module is copied during cell division **/
	boolean isCopiedWhenCellDivides();

	/** Get the probability of this behaviour module being inherited by a child agent **/
	double getInheritanceProbability();
	void setInheritanceProbability(double inheritance_probability);

	/** Get module id (String name) **/
	String getBehaviourId();

	/** Set the moduke id (String name) **/
	void setBehaviourId(String module_id);

	/** Set the module tpye (String type) **/
	void setBehaviourType(String module_type);

	String getBehaviourType();

	boolean isActive();

	void setActive(boolean active);

	boolean hasVolume();
	double getVolume();

}
