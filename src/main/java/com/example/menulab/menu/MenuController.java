package com.example.menulab.menu;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/menus")
public class MenuController {

    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("parentRows", menuService.findParentRows());
        model.addAttribute("prefixRows", menuService.findPrefixRows("0101010000"));
        return "menus/index";
    }

    @GetMapping("/parent")
    public String parent(Model model) {
        model.addAttribute("rows", menuService.findParentRows());
        model.addAttribute("menus", menuService.findParentTree());
        model.addAttribute("trace", menuService.parentTrace());
        return "menus/parent";
    }

    @GetMapping("/prefix")
    public String prefix(
        @RequestParam(defaultValue = "0101010000") String currentMId,
        Model model
    ) {
        model.addAttribute("rows", menuService.findPrefixRows(currentMId));
        model.addAttribute("menus", menuService.findPrefixTree(currentMId));
        model.addAttribute("trace", menuService.prefixTrace(currentMId));
        model.addAttribute("currentMId", currentMId);
        return "menus/prefix";
    }

    @GetMapping("/tree")
    public String tree(Model model) {
        model.addAttribute("menus", menuService.findTreeFromParentRows());
        model.addAttribute("trace", menuService.parentTrace());
        return "menus/tree";
    }

    @GetMapping("/compare")
    public String compare(Model model) {
        model.addAttribute("parentRows", menuService.findParentRows());
        model.addAttribute("parentMenus", menuService.findParentTree());
        model.addAttribute("prefixRows", menuService.findPrefixRows("0101010000"));
        model.addAttribute("prefixMenus", menuService.findPrefixTree("0101010000"));
        return "menus/compare";
    }

    @GetMapping("/admin")
    public String admin(Model model) {
        model.addAttribute("parentRows", menuService.findParentRows());
        model.addAttribute("parentMenus", menuService.findParentTree());
        model.addAttribute("prefixRows", menuService.findPrefixRows("0101010000"));
        model.addAttribute("prefixMenus", menuService.findPrefixTree("0101010000"));
        return "menus/admin";
    }

    @PostMapping("/admin/parent")
    public String createParent(MenuCreateRequest request, RedirectAttributes redirectAttributes) {
        menuService.createParentMenu(request);
        redirectAttributes.addFlashAttribute("message", "parentId 방식 메뉴를 생성했습니다.");
        return "redirect:/menus/admin";
    }

    @PostMapping("/admin/parent/{id}/update")
    public String updateParent(
        @PathVariable Long id,
        MenuUpdateRequest request,
        RedirectAttributes redirectAttributes
    ) {
        menuService.updateParentMenu(new MenuUpdateRequest(
            id,
            request.mId(),
            request.menuName(),
            request.url(),
            request.sortOrder()
        ));
        redirectAttributes.addFlashAttribute("message", "parentId 방식 메뉴를 수정했습니다.");
        return "redirect:/menus/admin";
    }

    @PostMapping("/admin/parent/{id}/delete")
    public String deleteParent(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        menuService.deleteParentMenu(id);
        redirectAttributes.addFlashAttribute("message", "parentId 방식 메뉴와 하위 메뉴를 삭제 처리했습니다.");
        return "redirect:/menus/admin";
    }

    @PostMapping("/admin/prefix")
    public String createPrefix(MenuCreateRequest request, RedirectAttributes redirectAttributes) {
        String createdMId = menuService.createPrefixMenu(request);
        redirectAttributes.addFlashAttribute("message", "mId prefix 방식 메뉴를 생성했습니다: " + createdMId);
        return "redirect:/menus/admin";
    }

    @PostMapping("/admin/prefix/{mId}/update")
    public String updatePrefix(
        @PathVariable String mId,
        MenuUpdateRequest request,
        RedirectAttributes redirectAttributes
    ) {
        menuService.updatePrefixMenu(new MenuUpdateRequest(
            request.id(),
            mId,
            request.menuName(),
            request.url(),
            request.sortOrder()
        ));
        redirectAttributes.addFlashAttribute("message", "mId prefix 방식 메뉴를 수정했습니다.");
        return "redirect:/menus/admin";
    }

    @PostMapping("/admin/prefix/{mId}/delete")
    public String deletePrefix(@PathVariable String mId, RedirectAttributes redirectAttributes) {
        menuService.deletePrefixMenu(mId);
        redirectAttributes.addFlashAttribute("message", "mId prefix 방식 메뉴와 하위 메뉴를 삭제 처리했습니다.");
        return "redirect:/menus/admin";
    }
}
