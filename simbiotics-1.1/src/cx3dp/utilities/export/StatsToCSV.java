/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.utilities.export;

import simbiotics.core.engine.SimbioticsConfig;
import cx3dp.parallelization.communication.Hosts;
import cx3dp.utilities.Timer;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

public class StatsToCSV implements IExporter {

	private transient String filename;
	private StringBuffer out = new StringBuffer(8*1024*1024);
	public StatsToCSV()
	{
		
	}

	public  void printHeader(){
		
			out.append("pref_"+ SimbioticsConfig.complex_workers +";");
			out.append("phys_"+ SimbioticsConfig.complex_workers +";");
			out.append("bio_"+ SimbioticsConfig.complex_workers +";");
			out.append("apply_"+ SimbioticsConfig.complex_workers +";");
			out.append("no exp"+ SimbioticsConfig.complex_workers +";");
			out.append("tot_"+ SimbioticsConfig.complex_workers +"");
			out.append("\n");
	}

	public void process(){
		if(filename==null )
		{	filename = Hosts.getHostName(Hosts.getLocalHost())+""+Hosts.getPort(Hosts.getLocalHost())+"_c"+ SimbioticsConfig.complex_workers +".csv";
			printHeader();
		}
		out.append(Timer.getTimerTime("prefetch")+";");
		out.append(Timer.getTimerTime("physics")+";");
		out.append(Timer.getTimerTime("bio")+";");;
		out.append(Timer.getTimerTime("apply")+";");
		out.append(Timer.getTimerTime("tot_time_noexp")+";");
		out.append(Timer.getLastTotal()+"");
		out.append("\n");
	}
	
	public void writeToFile()
	{
		FileWriter outFile;
		try {
			outFile = new FileWriter(filename,false);
			PrintWriter p = new PrintWriter(outFile);
			p.println(this.out.toString());
			p.close();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
	}
	

}
