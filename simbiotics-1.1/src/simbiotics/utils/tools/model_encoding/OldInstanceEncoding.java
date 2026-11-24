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

package simbiotics.utils.tools.model_encoding;

import simbiotics.library.agents.Cell;

/**
 * Utility class for storing information on a Cell for the XML export
 * @author fredericzubler
 *
 */
public class OldInstanceEncoding {
	
	private Cell c;
	private int id = 0;
	
	public OldInstanceEncoding(){}
	public OldInstanceEncoding(Cell c, int id) {
		super();
		this.c = c;
		this.id = id;
	}

	public void setCell(Cell cell) {
		this.c = cell;
	}
	public int getId() {
		return id;
	}
	public void setId(int id) {
		this.id = id;
	}
}
