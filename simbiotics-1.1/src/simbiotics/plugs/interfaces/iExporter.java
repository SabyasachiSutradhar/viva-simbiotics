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

import simbiotics.core.model.Model;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 21/01/16.
 */
public interface iExporter {
    void init(Model model);
    void run();
    void execute();
    void finish();
    void finish(boolean close, boolean export_silently);
    void setExporterId(String exporter_id);
    String getExporterID();
    String getExporterType();
    void setFilepath(String filepath);

    void serialize(DataOutputStream os) throws IOException;
    void deserialize(DataInputStream is) throws IOException;

    void print(String str);
    void println();
    void println(String str);
}
