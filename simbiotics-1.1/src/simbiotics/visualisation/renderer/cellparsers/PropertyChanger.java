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

package simbiotics.visualisation.renderer.cellparsers;

import simbiotics.visualisation.renderer.modulator.iModulator;
import simbiotics.utils.tools.model_encoding.CellEncoding;

/**
 * Created by jonny on 31/05/16.
 */
public class PropertyChanger<T> implements iProcessor<CellEncoding, CellEncoding> {
    private String property_id;
    private String payload_id;
    private T target;
    private Object payload;

    public PropertyChanger(){}
    public PropertyChanger(String property_id, T target, Object payload){
        this.property_id = property_id;
        this.payload_id = property_id;
        this.target = target;
        this.payload = payload;
    }

    public PropertyChanger(String target_id, T target, String payload_id, Object payload){
        this.property_id = target_id;
        this.payload_id = payload_id;
        this.target = target;
        this.payload = payload;
    }

    public PropertyChanger(String target_id, String payload_id, Object payload){
        this.property_id = target_id;
        this.payload_id = payload_id;
        this.payload = payload;
    }

    public CellEncoding parse(CellEncoding cell_data){
        if(target == null)
            cell_data.addData(payload_id, (payload instanceof iModulator ? ((iModulator)payload).modulate(cell_data.getData(property_id), payload) : payload));
        else if(cell_data.getData(property_id).equals(target))
            cell_data.addData(payload_id, (payload instanceof iModulator ? ((iModulator)payload).modulate(cell_data.getData(property_id), payload) : payload));
        return cell_data;
    }
}
