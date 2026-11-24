/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.utilities.export;

import simbiotics.plugs.base.Agent;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.model.World;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

import simbiotics.library.agents.Cell;

public class NeredaExport implements IExporter {

	StringBuffer b;
	@Override
	public void process() {
		b = new StringBuffer();
		b.append("<cells>\n");
		for(Geometry g: World.getInstance().getGeometryList())
		{
			
			Agent a = g.getAgent();
		}
		b.append("</cells>\n");
		
	}

	public void processSoma(Cell s,StringBuffer b,String ident)
	{
		long id = s.getBody().getSoNode().getID();
	//	String type = s.getId();
	//	b.append(ident+"<cell id=\""+id+"\" type=\""+type+"\">\n");
		b.append(ident+"</cell>\n");
	}

	public void writeToFile(String filename)
	{
		FileWriter outFile;
		try {
			outFile = new FileWriter(filename,false);
			PrintWriter p = new PrintWriter(outFile);
			p.println(b);
			p.close();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
	}
}
