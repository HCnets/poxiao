
// 自动翻页收集器 - 收集所有页面的课程ID
(function() {
    console.log('=== 自动翻页课程ID收集器 ===');
    console.log('注意：请确保在选课页面，且能看到课程列表\n');
    
    var vue = document.querySelector('#app').__vue__;
    var allCourses = [];
    var currentPage = 1;
    var totalPages = 1;
    var isRunning = true;
    
    function sleep(ms) {
        return new Promise(function(resolve) {
            setTimeout(resolve, ms);
        });
    }
    
    function getCurrentPageData() {
        var courses = [];
        var sources = [vue.data, vue.dataList, vue.data1, vue.data2, vue.data3];
        
        for (var s = 0; s < sources.length; s++) {
            var source = sources[s];
            if (source && source.length > 0) {
                for (var i = 0; i < source.length; i++) {
                    var item = source[i];
                    if (item && item.kcid) {
                        courses.push({
                            kcid: item.kcid,
                            kcdm: item.kcdm || '',
                            kcmc: item.kcmc || item.kcmc_en || '',
                            kcsqid: item.kcsqid || '',
                            rwh: item.rwh || ''
                        });
                    }
                }
            }
        }
        return courses;
    }
    
    function getPaginationInfo() {
        var page = vue.page || 1;
        var pageSize = vue.pageSizeOpts ? (vue.pageSizeOpts[0] || 10) : 10;
        
        return {
            currentPage: page,
            pageSize: pageSize
        };
    }
    
    async function goToNextPage() {
        console.log('尝试翻到下一页...');
        
        if (vue.handlePage) {
            vue.handlePage(currentPage + 1);
            await sleep(2000);
            return true;
        }
        
        if (vue.queryKxrw) {
            vue.page = currentPage + 1;
            vue.queryKxrw();
            await sleep(2000);
            return true;
        }
        
        var nextBtn = document.querySelector('.ivu-page-next');
        if (nextBtn && !nextBtn.classList.contains('ivu-page-disabled')) {
            nextBtn.click();
            await sleep(2000);
            return true;
        }
        
        return false;
    }
    
    async function collectAllPages() {
        console.log('开始收集...\n');
        
        while (isRunning) {
            console.log('--- 第 ' + currentPage + ' 页 ---');
            
            await sleep(1000);
            
            var courses = getCurrentPageData();
            console.log('当前页找到 ' + courses.length + ' 个课程');
            
            for (var i = 0; i < courses.length; i++) {
                var course = courses[i];
                var exists = false;
                for (var j = 0; j < allCourses.length; j++) {
                    if (allCourses[j].kcid === course.kcid) {
                        exists = true;
                        break;
                    }
                }
                if (!exists) {
                    allCourses.push(course);
                    console.log('  + ' + course.kcid + ' - ' + (course.kcmc || course.kcdm));
                }
            }
            
            console.log('已收集总数: ' + allCourses.length + '\n');
            
            var hasNext = await goToNextPage();
            if (!hasNext) {
                console.log('无法继续翻页，停止收集');
                break;
            }
            
            currentPage++;
            
            // 防止无限循环的安全机制
            const MAX_PAGES = 200; // 调整到了200页，足够覆盖60多页的情况
            if (currentPage > MAX_PAGES) {
                console.log('已收集' + MAX_PAGES + '页，为防止无限循环，停止收集');
                break;
            }
            
            if (courses.length === 0 && currentPage > 3) {
                console.log('连续多页没有数据，停止收集');
                break;
            }
        }
        
        return allCourses;
    }
    
    function exportAndDownload() {
        var result = {
            total: allCourses.length,
            timestamp: new Date().toISOString(),
            pages: currentPage,
            courses: allCourses
        };
        
        var jsonStr = JSON.stringify(result, null, 2);
        
        var textarea = document.createElement('textarea');
        textarea.value = jsonStr;
        document.body.appendChild(textarea);
        textarea.select();
        document.execCommand('copy');
        document.body.removeChild(textarea);
        
        var blob = new Blob([jsonStr], { type: 'application/json' });
        var url = URL.createObjectURL(blob);
        var a = document.createElement('a');
        a.href = url;
        a.download = 'all_course_ids.json';
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(url);
        
        console.log('\n' + '========================================');
        console.log('收集完成！');
        console.log('  - 总页数: ' + currentPage);
        console.log('  - 总课程数: ' + allCourses.length);
        console.log('  - 已复制到剪贴板');
        console.log('  - 已下载 all_course_ids.json');
        console.log('========================================');
    }
    
    collectAllPages().then(function() {
        exportAndDownload();
    }).catch(function(err) {
        console.error('收集过程出错:', err);
        if (allCourses.length > 0) {
            console.log('尝试导出已收集的数据...');
            exportAndDownload();
        }
    });
})();
