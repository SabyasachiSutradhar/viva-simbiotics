from kivy.app import App
from qWidgets import *
import qUtility
import time

from kivy.clock import Clock, mainthread
from qEventManager import *
import qEventManager
from qTreeWidgets import SearchViewButton

class qSearchManager(object):
	search_mode = "roots"	
	search_nodes = {}
	all_search_items = None	
	last_selected_search_item = None
	delay_on_focus = 250
    
	def __init__(self, model_editor):
		self.model_editor = model_editor
	
	@mainthread	 
	def openSearch(self, data, popup=None):
		if popup:
			self.model_editor.closePopup()
		app = App.get_running_app()
		if not app.root.current == "model_edit":
			return
		
		if self.model_editor.search_box:
			return
			
		
		larger_fontsize = app.fontsize("subheading_font_size")	
		fontsize = app.fontsize("label_font_size")
		in_library = False
		if qUtility.isLibraryShowing(self.model_editor):
			data["mode"] = "library_viewer"
			in_library = True
		
		if not data:
			print "Error! Can not open the search as no model has been defined"
			return
			
		data['viewing_library'] = in_library
		
		search_box = SearchBox()
		if in_library:
			search_box.size_hint_x = 0.5
			search_box.size_hint_y = 0.6	
		else:
			search_box.size_hint_x = 0.3
			search_box.size_hint_y = 0.6
			
		search_box.pos = ((self.model_editor.width/2)-(search_box.width/2), (self.model_editor.height/2)-(search_box.height/2))
		
		search_box.cols = 1
		search_box.row_force_default = False
		search_box.add_widget(TransparentLabel(size_hint_y=None, height=0.05))
		search_box.mode = data.get('mode')
		
		banner = DialogBanner(search_box)
		banner.size_hint_y=0.15
		
		label = None
		if data.get('mode') == "library_viewer":
			label = Label(text="To narrow search results type part\nof the library module name you're searching for:", font_size=larger_fontsize)
			banner.header.text = "Selecting a library module"
		if data.get('mode') == "roots":
			label = Label(text="To narrow search results type part\nof the definition name you're adding to:", font_size=larger_fontsize)
			banner.header.text = "Add a new module to a definition"
		if data.get('mode') == "all":
			label = Label(text="To narrow search results type part\nof the module name you're searching for:", font_size=larger_fontsize)
			banner.header.text = "Find a defined module"
		if data.get('mode') == "interface":
			label = Label(text="To narrow search results type part\nof the interface component you're searching for:", font_size=larger_fontsize)
			banner.header.text = "Find an interface component"
			
		banner.title_length = len(banner.header.text)
		
		if not label:
			return
			
		label.size_hint_y = None
		label.height = 100
		text_input = MyTextInput(font_size=fontsize)
		text_input.bind(text=self.searchForString)
		text_input.size_hint_y = None
		text_input.height = 60
		
		a_grid = GridLayout()
		a_grid.cols = 3
		a_grid.row_force_default = False
		a_grid.size_hint_y = None
		a_grid.height = 60
		
		a_grid.add_widget(TransparentLabel(size_hint_x=0.15))
		a_grid.add_widget(text_input)
		a_grid.add_widget(TransparentLabel(size_hint_x=0.15))
		
		search_box.add_widget(banner)
		search_box.add_widget(label)
		search_box.add_widget(a_grid)
		search_box.add_widget(TransparentLabel(size_hint_y=0.1))
		search_box.add_widget(Label(text="Use [i]up/down arrow keys[/i] or [i]mouse[/i] to select the item, then press [b]Enter[/b]", markup=True, font_size=app.fontsize("label_font_size"), size_hint_y=0.15))
		search_box.add_widget(TransparentLabel(size_hint_y=0.1))
		
		search_results = self.getSearchItems(search_box, text_input, data)
		if len(search_results) == 0:
			search_box.add_widget(Label(text="There aren't any modules defined in the current model", markup=True, font_size=app.fontsize("label_font_size"), size_hint_y=0.15))
		#self.search_list_adapter = ListAdapter(data=["Item #{0}".format(i) for i in range(10)], cls=ListItemButton, sorted_keys=[])
		self.search_list_adapter = ListAdapter(data=search_results, cls=SearchViewButton, sorted_keys=[])
		self.search_list_adapter.bind(on_selection_change=self.selection_change)
		self.search_list_view = ListView(adapter=self.search_list_adapter)
  
		search_box.add_widget(self.search_list_view)
		#search_box.add_widget(Button(text="select random item", on_press=self.callback))
		self.change_from_code = False
		
		if qUtility.isLibraryShowing(self.model_editor):
			qUtility.addWidget(self.model_editor, search_box, self.model_editor.current_popup.grid)
		else:
			qUtility.addWidget(self.model_editor, search_box)
		
		self.all_search_items = []
		self.model_editor.search_box = search_box
		
		data = {}
		data["conditions"] = "time_passed("+str(self.delay_on_focus)+")"
		data["actions"] = "focus(text_input())"
		data["payload"] = text_input
		data["birth_time"] = int(round(time.time() * 1000))
		
		qEventManager.postEvent(Event("focus_on", "trigger", "focus_text_input", data))
		self.model_editor.keyboard_manager.listenFor(self.delay_on_focus)
    
	def searchForString(self, instance, value):
		adapter = self.search_list_adapter
		if not adapter:
			return
			
		if not self.all_search_items or len(self.all_search_items) == 0:
			self.all_search_items = adapter.data
		results = []
		for item in self.all_search_items:
			if value.lower() in item.lower():
				results.append(item)
		self.search_list_adapter.data = results
		
		if len(self.search_list_adapter.selection) == 0:
			if len(self.search_list_adapter.data) > 0:
				self.search_list_adapter.get_view(0).trigger_action(duration=0)
		self.search_list_view._trigger_reset_populate()
		
		
	def getSearchItems(self, search_box, text_input, data):
		search_string = text_input.text
		viewing_library = data.get('viewing_library')
		app = App.get_running_app()
		the_model_tree = app.root.get_screen("model_edit").ids.model_tree
		results = []
		self.search_mode = data.get('mode')
		
		## if searching for interface component
		if self.search_mode == "interface":
			return ["filebar", "config_editor", "model_editor", "display_panel", "button_panel", "info_display"]
			
		## if searching in the library
		if viewing_library:
			module_type = data.get('module_type')
			for node in self.model_editor.current_popup.tree.iterate_all_nodes():
				if not node.text in self.model_editor.valid_modules and not node.text == "Library":# and not node.text == self.model_editor.selected.text:
					if node.text in results:
						continue
					results.append(node.text)
					self.search_nodes[node.text] = node
					
		## if searching in the model
		else:
			for node in the_model_tree.iterate_all_nodes():
				if self.isSelectable(node, data):
					if node.text in results:
						continue
					results.append(node.text)
					self.search_nodes[node.text] = node
					
		return results
		
	def isSelectable(self, node, data):
		if self.search_mode == "roots":
			if hasattr(node, "path"):
				return self.model_editor.isARootModule(node.text, node.path)
		return qUtility.isALibraryModule(self.model_editor, node)	
		invalid = ["Model","Config","Library",self.model_editor.model_file, self.model_editor.config_file,"constants"]
		#return not node.text in invalid and node.text not in self.valid_modules and not self.isConstant(node.text)
				
	def isConstant(self, value):
		constants = self.model_editor.tree_manager.getEntryDataFrom("constants", self.model_editor.model_tree)
		for constant in constants:
			if constant.get('id') == value:
				return True
		return False
			
    #def updateSearchList(self):
	#	self.search_list_adapter = ListAdapter(data=["Item #{0}".format(i) for i in range(10)], cls=ListItemButton, sorted_keys=[])
	#	self.search_list_adapter.bind(on_selection_change=self.selection_change)
		
		
	def callback(self, instance):
		index = int(random.random() * 8)
		self.change_from_code = True
		if not self.search_list_adapter.get_view(index).is_selected:
			self.search_list_adapter.get_view(index).trigger_action(duration=0)
		self.change_from_code = False

	def selection_change(self, adapter, *args):
		try:
			self.last_selected_search_item = self.search_list_adapter.selection[0].text
		except:
			pass
		if self.change_from_code:
			print "selection change from code"
		else:
			print "selection changed by click"
	
	def getSelectedIndex(self):
		index = 0
		for item in self.search_list_adapter.data:
			if item == self.search_list_adapter.selection[0].text:
				break
			index = index + 1
		return index

	@mainthread
	def navigateWithEnter(self, cmd, cmd_data):
		if cmd == "enter":
			
			## selected a library module which is being search for
			if cmd_data == "select_library_module":
				self.closeSearchBox()
				item = self.last_selected_search_item

				if qUtility.isLibraryShowing(self.model_editor):
					tree = self.model_editor.current_popup.tree
					for node in tree.iterate_all_nodes():
						if node.text == item:
							tree.select_node(node)
							#self.model_editor.selected = node
							#self.model_editor.target_node = self.model_editor.model_file+"/"+node.path[:-1]
							node.on_touch_down(None)
							self.model_editor.display_manager.updatePropertyWindow()
							self.model_editor.display_manager.updateDescriptionWindow(node.text)
							
			
			## searching for an interface component
			if cmd_data == "interface_search":
				item = self.model_editor.search_manager.last_selected_search_item
				self.model_editor.display_manager.highlightInterfaceFor(item, 2000, False)
				self.closeSearchBox()
					
	@mainthread				
	def navigateWithArrows(self, cmd):
		if self.model_editor.search_box:
			
			if cmd == "down":
				new_index = self.getSelectedIndex()+1
				if new_index > len(self.search_list_adapter.data):
					new_index = len(self.search_list_adapter.data)-1
				if not self.search_list_adapter.get_view(new_index):
					return
				if not self.search_list_adapter.get_view(new_index).is_selected:
					self.search_list_adapter.get_view(new_index).trigger_action(duration=0)
					
			if cmd == "up":
				new_index = self.getSelectedIndex()-1
				if new_index < 0:
					new_index = 0
				tmp = self.search_list_adapter.get_view(new_index)
				if not tmp:
					return
					
				if not self.search_list_adapter.get_view(new_index).is_selected:
					self.search_list_adapter.get_view(new_index).trigger_action(duration=0)
			
	@mainthread 
	def selectSearchItem(self):
		item = self.last_selected_search_item
		
		if not item:
			return
		
		self.closeSearchBox()
		node = self.search_nodes.get(item)
		self.model_editor.model_edit_tree_obj.select_node(node)
		self.model_editor.target_node = node.path+item
		self.model_editor.selected = node
		
		if self.search_mode == "roots":
			self.model_editor.selected = node
			self.model_editor.target_node = self.model_editor.model_file+"/"+node.path[:-1]
			self.model_editor.popup_manager.open_popup("load_module", {"the_key":item,"the_path":node.path})	
		if self.search_mode == "all":
			self.closeSearchBox()
			self.model_editor.tree_manager.openAllParents(node)
			self.model_editor.model_edit_tree_obj.select_node(node)
		
	@mainthread 
	def closeSearchBox(self):
		if self.model_editor.search_box:
			self.model_editor.remove_widget(self.model_editor.search_box)
			
			
			if self.model_editor.current_popup:
				if hasattr(self.model_editor.current_popup, "popup_id"):
					if self.model_editor.current_popup.popup_id == "add_module_popup":
						if self.model_editor.current_popup.grid:
							self.model_editor.current_popup.grid.remove_widget(self.model_editor.search_box)	
					
		self.model_editor.search_box = None		
		self.all_search_items = None
