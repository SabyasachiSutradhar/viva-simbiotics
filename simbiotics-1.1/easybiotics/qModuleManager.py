import glob, os
import qUtility
import json
from qWidgets import *
import copy

class qModuleManager(object):
	
	module_name = ""
	export_dependencies = True
	
	def __init__(self, model_editor):
		self.model_editor = model_editor
		
	def updateModuleName(self, instance, value):
		self.module_name = value
			
	def updateExportDependencies(self, instance, value):
		if not value or value == "false" or value == "False":
			self.export_dependencies = False
		else:
			self.export_dependencies = True
		print self.export_dependencies
		
	def exportModule(self, node, popup=None, new_name=None):
		if not node:
			return {}
		
		if popup:
			new_name = self.module_name
		else:
			new_name = node.text
			
		self.module_name = new_name
		
		old_name = node.text
		
		to_substitute = {}
		if not new_name == old_name:
			to_substitute[old_name] = new_name
		
		encoding = []
		encoding.append(self.createEncodingData("file_name", new_name))
		save_structure = self.recursivelyExportModule(node, new_name, to_substitute, encoding)
			
		if popup:
			qUtility.getModelEditorScreen().closePopupAndBubble(popup)
		else:
			app = App.get_running_app()     
			popup = EmptyGridPopup()
			popup.open()
			popup.title = "Export module"
			#popup.target = the_target
			popup.size_hint = (.5, .6)
			popup.grid.cols = 2
			
			
			label = Label(text="Name", font_size=app.fontsize("subheading_font_size"))
			name_input = TextInput(text=new_name, font_size=app.fontsize("subheading_font_size"))
			name_input.bind(text=self.updateModuleName)
			
			label2 = Label(text="Export dependencies?", font_size=app.fontsize("subheading_font_size"))
			dependencies_switch = Switch(active=self.export_dependencies)
			dependencies_switch.bind(active=self.updateExportDependencies)
			
			the_dependency_list = qUtility.getModelEditorScreen().tree_manager.getEntryDataFrom("dependencies", save_structure)
			dependency_list = ""	
			for dependency in the_dependency_list:
				name = qUtility.getModelEditorScreen().tree_manager.getEntryDataFrom("name", dependency)
				dependency_list = dependency_list + str(name) + ", "
			dependency_list = dependency_list[:-2]
			
			label3 = Label(text="Dependencies", font_size=app.fontsize("subheading_font_size"), color=[0.6, 0.6, 0.6, 0.7])
			dependencies_list = Label(text=str(dependency_list), font_size=app.fontsize("subheading_font_size"), color=[0.6, 0.6, 0.6, 0.7])
			
			cancel = Button(text="Cancel", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: qUtility.getModelEditorScreen().closePopupAndBubble(popup), background_color=[0.6, 0.58, 0.65, 0.75])
			export = Button(text="Export", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: self.exportModule(node, popup, new_name), background_color=[0.6, 0.58, 0.65, 0.75])
			
			inner_grid = GridLayout()
			inner_grid.cols = 2
			inner_grid.add_widget(cancel)
			inner_grid.add_widget(export)
			
			popup.grid.add_widget(label)
			popup.grid.add_widget(name_input)
			#popup.grid.add_widget(label2)
			#popup.grid.add_widget(dependencies_switch)
			popup.grid.add_widget(label3)
			popup.grid.add_widget(dependencies_list)
			popup.grid.add_widget(TransparentLabel())
			popup.grid.add_widget(inner_grid)
			
			return
			

		if not self.export_dependencies:
			print "\n\n\nNOT EXPORTING DEPENDENCIES\n\n\n"
			qUtility.getModelEditorScreen().tree_manager.removeEntryFrom("", "dependencies", save_structure)
		
		new_name = new_name.replace(" ", "")
		new_name = new_name.replace("\n", "")
		
		definition_type = node.path.split("/")[-2]
		file_name = new_name+".json"
		directory = "my_simbiotics/modules/"+definition_type
		destination = directory+"/"+file_name
		
		qUtility.mkdir_p(directory)
		save_structure["id"] = new_name
		with open(destination, 'w') as outfile:
			json.dump(save_structure, outfile)
		
		alert = AlertPopup()
		alert.open()
		alert.the_text.text = "Exported module [ "+str(old_name)+" ] as [ "+str(new_name)+" ] to the folder [ "+str(destination)+" ]"
		alert.the_text.font_size = App.get_running_app().fontsize("subheading_font_size")

		
	def recursivelyExportModule(self, node, module_id, to_substitute, encoding=None):
		if not encoding:
			encoding = []
		key = node.path + node.text
		data = self.model_editor.tree_manager.getEntryDataFrom(key, self.model_editor.master_tree)	
		data = copy.deepcopy(data)
		
		print "EXPORTING: " +str(key)
		print "with data: " + str(data)

		data = qUtility.doSubstitutions(data, to_substitute)
		
		module_name = node.text
		module_id = qUtility.getModuleIDFor(node.path, module_name)
		definition_type = node.path.split("/")[-2]
		if module_name in to_substitute.keys():
			module_name = to_substitute.get(module_id)
		
		encoding.append(self.createEncodingData("definition_type", definition_type))
		encoding.append(self.createEncodingData("key", key))
		encoding.append(self.createEncodingData("name", module_name))
		encoding.append(self.createEncodingData("module_id", module_id, to_substitute))
		encoding.append(self.createEncodingData("module_data", data))
		encoding.append(self.createEncodingData("dependencies", self.generateDependencies(node, module_id, data, to_substitute)))
	
		
		save_structure = {}
		save_structure['id'] = module_id
		save_structure['data'] = encoding
		return save_structure

	def createEncodingData(self, id, data, to_substitute=None):
		if to_substitute:
			if id in to_substitute.keys():
				id = to_substitute.get(id)
			if data in to_substitute.keys():
				if not id == "module_id":
					data = to_substitute.get(data)
		encoding = {}
		encoding['id'] = id
		encoding['data'] = data
		return encoding
		
	n = 0
	def generateDependencies(self, node, module_id, data, to_substitute):
		dependency_data = []
		
		for item in data:
			the_id = item.get('id')
			the_data = item.get('data')
			if not the_data or isinstance(the_data, float) or isinstance(the_data, int) or isinstance(the_data, bool):
				continue
			if len(the_data) == 0:
				continue
			if the_id in self.model_editor.parents.keys():
				some_data = self.generateDependencyData(node, module_id, the_data, to_substitute)
				if some_data:
					dependency_data.append(some_data)
					
			if the_id == "the_behaviours":
				for behaviour in the_data:
					some_data = self.generateDependencyData(node, module_id, behaviour.get('id'), to_substitute)
					if some_data:
						dependency_data.append(some_data)
					
		return dependency_data

	def generateDependencyData(self, node, module_id, the_data, to_substitute):
		dependency = self.model_editor.tree_manager.getNodeByText(the_data, 3)
		if not dependency:
			return None
		dependency_module_id = qUtility.getModuleIDFor(dependency.path, the_data)
		if dependency_module_id == module_id:
			return None
				
		tokens = node.path.split("/")
			
		for i in range(len(tokens)-1):
			if tokens[i] == self.model_editor.parents.get(module_id):
				return None

		return self.recursivelyExportModule(dependency, dependency_module_id, to_substitute)
			
	
