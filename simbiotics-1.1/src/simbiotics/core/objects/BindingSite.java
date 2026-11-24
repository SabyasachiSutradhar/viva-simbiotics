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

package simbiotics.core.objects;

import java.io.Serializable;

/**
 * Created by jonny
 *
 * BindingSite represents
 */
public class BindingSite implements Serializable {
	public String site_id = "";
	public boolean inherited = true;

	/** BindingSite constructor(s) **/
	public BindingSite(){}
	public BindingSite(String site_id){
		this(site_id, true);
	}
	public BindingSite(String site_id, boolean inherited){
		this.site_id = site_id;
		this.inherited = inherited;
	}

	/** Get a copy of this BindSite **/
	public BindingSite getCopy(){
		return new BindingSite(site_id, inherited);
	} 

	/** Returns true if this site is inherited on replication **/
	public boolean isInherited(){
		return inherited;
	}

	/** Set whether this site is inherited on replication **/
	public void setInherited(boolean inherited){
		this.inherited = inherited;
	}

	/** Get the id of this site **/
	public String getSiteId(){
		return site_id;
	}

	/** Set the id for this site **/
	public void setSiteId(String id){
		this.site_id = id;
	}
}

